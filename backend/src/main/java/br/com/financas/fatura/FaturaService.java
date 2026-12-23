package br.com.financas.fatura;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.financas.categoria.Categoria;
import br.com.financas.extrato.Conta;
import br.com.financas.parcelamento.Parcelamentos;
import br.com.financas.parcelamento.Parcelamentos.Cobranca;
import br.com.financas.parcelamento.Parcelamentos.Compra;
import br.com.financas.transacao.Transacao;
import br.com.financas.transacao.TransacaoRepository;
import br.com.financas.transacao.TransacaoService;

/** Mostra o cartão do jeito que ele é cobrado: por fatura, dividida em parcelas, compras e Pix no crédito. */
@Service
public class FaturaService {

    private static final int MESES_ANALISADOS = 13;

    public enum Grupo { PARCELA, COMPRA, PIX, PAGAMENTO }

    /**
     * @param vencimento null quando não se sabe, como em arquivos importados, que ficam agrupados por mês
     * @param ajustes    o que o total do banco tem além dos lançamentos: juros, antecipações, saldo anterior
     * @param pago      pagamentos feitos entre o fechamento desta fatura e o da seguinte
     * @param falta     quanto da fatura fechada esses pagamentos não cobriram
     * @param previsto   parcelas que ainda vão entrar antes de a fatura aberta fechar
     */
    public record Resumo(String mes, LocalDate vencimento, boolean aberta, BigDecimal total, BigDecimal parcelas,
                         BigDecimal compras, BigDecimal pix, BigDecimal ajustes, BigDecimal pago, BigDecimal falta,
                         BigDecimal previsto) {
    }

    public record Previsao(String mes, BigDecimal total) {
    }

    /** faturas: da mais nova para a mais antiga. proximas: só o que as parcelas já comprometem. */
    public record Painel(List<Resumo> faturas, List<Compra> parceladas, BigDecimal restante, List<Previsao> proximas) {
    }

    public record ItemDaFatura(Grupo grupo, TransacaoService.Item transacao) {
    }

    /** Uma fatura e o critério que diz quais lançamentos são dela. */
    private record Periodo(String mes, LocalDate vencimento, boolean aberta, BigDecimal totalDoBanco,
                           Predicate<Transacao> contem, Predicate<Transacao> paga) {
    }

    private final TransacaoRepository transacoes;
    private final FaturaRepository faturas;

    public FaturaService(TransacaoRepository transacoes, FaturaRepository faturas) {
        this.transacoes = transacoes;
        this.faturas = faturas;
    }

    @Transactional(readOnly = true)
    public Painel painel() {
        LocalDate hoje = LocalDate.now();
        List<Transacao> tudo = doCartao(hoje);
        List<Transacao> doCartao = semPagamentos(tudo);
        List<Fatura> fechadas = faturas.findAllByOrderByVencimentoDesc();
        List<Compra> parceladas = Parcelamentos.emAndamento(doCartao.stream()
            .filter(t -> t.getValor().signum() < 0)
            .map(t -> new Cobranca(t.getData(), t.getValor().negate(), t.getDescricao(), t.getParcela(),
                t.getTotalParcelas(), t.getCategoria()))
            .toList(), hoje);

        LocalDate fechamento = fechadas.isEmpty()
            ? YearMonth.from(hoje).atEndOfMonth()
            : corte(doCartao, fechadas.getFirst()).plusMonths(1);
        YearMonth atual = fechadas.isEmpty()
            ? YearMonth.from(hoje)
            : YearMonth.from(fechadas.getFirst().getVencimento()).plusMonths(1);
        Map<YearMonth, BigDecimal> porFatura = distribuir(parceladas, fechamento, atual);
        BigDecimal previsto = porFatura.getOrDefault(atual, BigDecimal.ZERO);

        List<Resumo> resumos = periodos(doCartao, fechadas).stream()
            .map(p -> resumir(p, tudo, p.aberta() ? previsto : BigDecimal.ZERO))
            .toList();
        return new Painel(resumos, parceladas,
            parceladas.stream().map(Compra::restante).reduce(BigDecimal.ZERO, BigDecimal::add),
            porFatura.entrySet().stream().filter(e -> e.getKey().isAfter(atual))
                .map(e -> new Previsao(e.getKey().toString(), e.getValue())).toList());
    }

    @Transactional(readOnly = true)
    public List<ItemDaFatura> itens(String mes) {
        List<Transacao> tudo = doCartao(LocalDate.now());
        Periodo periodo = periodos(semPagamentos(tudo), faturas.findAllByOrderByVencimentoDesc()).stream()
            .filter(p -> p.mes().equals(mes)).findFirst()
            .orElseThrow(() -> new NoSuchElementException("Esta fatura não existe mais. Atualize a página."));
        return tudo.stream().filter(t -> ehPagamento(t) ? periodo.paga().test(t) : periodo.contem().test(t))
            .map(t -> new ItemDaFatura(grupo(t), TransacaoService.Item.de(t)))
            .toList();
    }

    private List<Transacao> doCartao(LocalDate hoje) {
        return transacoes.findByDataBetweenOrderByDataDescIdDesc(hoje.minusMonths(MESES_ANALISADOS), hoje).stream()
            .filter(t -> t.getConta() == Conta.CARTAO_CREDITO)
            .toList();
    }

    private static List<Transacao> semPagamentos(List<Transacao> doCartao) {
        return doCartao.stream().filter(t -> !ehPagamento(t)).toList();
    }

    private static boolean ehPagamento(Transacao t) {
        return t.getCategoria() == Categoria.PAGAMENTO_FATURA;
    }

    private static List<Periodo> periodos(List<Transacao> doCartao, List<Fatura> fechadas) {
        List<Periodo> periodos = new ArrayList<>();
        if (fechadas.isEmpty()) {
            YearMonth atual = YearMonth.now();
            doCartao.stream().map(t -> YearMonth.from(t.getData())).distinct().sorted(Comparator.reverseOrder())
                .forEach(mes -> periodos.add(new Periodo(mes.toString(), null, mes.equals(atual), null,
                    t -> YearMonth.from(t.getData()).equals(mes), t -> YearMonth.from(t.getData()).equals(mes))));
            return periodos;
        }
        Fatura ultima = fechadas.getFirst();
        LocalDate corte = corte(doCartao, ultima);
        periodos.add(new Periodo(YearMonth.from(ultima.getVencimento()).plusMonths(1).toString(), null, true, null,
            t -> t.getFatura() == null && !t.getData().isBefore(corte), t -> false));
        LocalDate fechamentoSeguinte = LocalDate.MAX;
        for (Fatura f : fechadas) {
            LocalDate fechamento = corte(doCartao, f);
            LocalDate ate = fechamentoSeguinte;
            periodos.add(new Periodo(YearMonth.from(f.getVencimento()).toString(), f.getVencimento(), false,
                f.getTotal(), t -> f.getVencimento().equals(t.getFatura()),
                t -> t.getData().isAfter(fechamento) && !t.getData().isAfter(ate)));
            fechamentoSeguinte = fechamento;
        }
        return periodos;
    }

    /** O banco não informa o dia do fechamento; a última compra da fatura fechada é a melhor pista. */
    private static LocalDate corte(List<Transacao> doCartao, Fatura fechada) {
        return doCartao.stream().filter(t -> fechada.getVencimento().equals(t.getFatura()))
            .map(Transacao::getData).max(LocalDate::compareTo)
            .orElse(fechada.getVencimento().minusDays(10));
    }

    private static Map<YearMonth, BigDecimal> distribuir(List<Compra> parceladas, LocalDate fechamento, YearMonth atual) {
        Map<YearMonth, BigDecimal> porFatura = new TreeMap<>();
        for (Compra compra : parceladas) {
            for (int i = 1; i <= compra.faltam(); i++) {
                LocalDate data = compra.ultima().plusMonths(i);
                int adiante = 0;
                while (data.isAfter(fechamento.plusMonths(adiante))) {
                    adiante++;
                }
                porFatura.merge(atual.plusMonths(adiante), compra.valor(), BigDecimal::add);
            }
        }
        return porFatura;
    }

    private static Resumo resumir(Periodo periodo, List<Transacao> tudo, BigDecimal previsto) {
        BigDecimal pago = tudo.stream().filter(t -> ehPagamento(t) && periodo.paga().test(t))
            .map(Transacao::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<Grupo, BigDecimal> somas = semPagamentos(tudo).stream().filter(periodo.contem())
            .collect(Collectors.groupingBy(FaturaService::grupo,
                Collectors.reducing(BigDecimal.ZERO, t -> t.getValor().negate(), BigDecimal::add)));
        BigDecimal parcelas = somas.getOrDefault(Grupo.PARCELA, BigDecimal.ZERO);
        BigDecimal compras = somas.getOrDefault(Grupo.COMPRA, BigDecimal.ZERO);
        BigDecimal pix = somas.getOrDefault(Grupo.PIX, BigDecimal.ZERO);
        BigDecimal soma = parcelas.add(compras).add(pix);
        BigDecimal total = periodo.totalDoBanco() == null ? soma : periodo.totalDoBanco();
        return new Resumo(periodo.mes(), periodo.vencimento(), periodo.aberta(), total, parcelas, compras, pix,
            total.subtract(soma), pago,
            periodo.totalDoBanco() == null ? BigDecimal.ZERO : total.subtract(pago).max(BigDecimal.ZERO), previsto);
    }

    private static Grupo grupo(Transacao t) {
        if (ehPagamento(t)) {
            return Grupo.PAGAMENTO;
        }
        if (t.getCategoria() == Categoria.PIX_CREDITO) {
            return Grupo.PIX;
        }
        return Parcelamentos.ehParcela(t.getTotalParcelas(), t.getDescricao()) ? Grupo.PARCELA : Grupo.COMPRA;
    }
}
