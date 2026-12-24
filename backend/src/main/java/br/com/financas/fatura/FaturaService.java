package br.com.financas.fatura;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.financas.categoria.Categoria;
import br.com.financas.categoria.Categorizador;
import br.com.financas.extrato.Conta;
import br.com.financas.parcelamento.Apelido;
import br.com.financas.parcelamento.ApelidoRepository;
import br.com.financas.parcelamento.Parcelamentos;
import br.com.financas.parcelamento.Parcelamentos.Cobranca;
import br.com.financas.parcelamento.Parcelamentos.Compra;
import br.com.financas.transacao.Transacao;
import br.com.financas.transacao.TransacaoRepository;
import br.com.financas.transacao.TransacaoService;

/** Mostra o cartão do jeito que ele é cobrado: por fatura, dividida em parcelas, compras, compras variáveis e Pix no crédito. */
@Service
public class FaturaService {

    private static final int MESES_ANALISADOS = 13;

    public enum Grupo { PARCELA, COMPRA, VARIAVEL, PIX, PAGAMENTO }

    /**
     * @param vencimento null quando não se sabe, como em arquivos importados, que ficam agrupados por mês
     * @param ajustes    o que o total do banco tem além dos lançamentos: juros, antecipações, saldo anterior
     * @param pago       na fechada, o que foi pago dela; na aberta, o que foi adiantado
     * @param falta     quanto da fatura fechada esses pagamentos não cobriram
     * @param previsto   parcelas que ainda vão entrar antes de a fatura aberta fechar
     * @param semDetalhe parte do total que o banco já cobra sem dizer de qual compra é; só na fatura aberta
     */
    public record Resumo(String mes, LocalDate vencimento, boolean aberta, BigDecimal total, BigDecimal parcelas,
                         BigDecimal compras, BigDecimal pix, BigDecimal ajustes, BigDecimal pago, BigDecimal falta,
                         BigDecimal previsto, BigDecimal semDetalhe, BigDecimal variaveis,
                         List<Parte> partes) {
    }

    /**
     * Um pedaço da fatura. As partes, com ajustes e semDetalhe, somam o total.
     *
     * @param categoria só nas compras comuns, que se dividem por categoria; null nos outros grupos
     */
    public record Parte(Grupo grupo, Categoria categoria, BigDecimal total) {
    }

    /** apelido: o nome dado pela pessoa, ou null. */
    public record ParcelaPrevista(String nome, int parcela, int totalParcelas, BigDecimal valor, String apelido) {
    }

    /** parcelas: da maior para a menor; somam o total. */
    public record Previsao(String mes, BigDecimal total, List<ParcelaPrevista> parcelas) {
    }

    /** faturas: da mais nova para a mais antiga. proximas: só o que as parcelas já comprometem. */
    public record Painel(List<Resumo> faturas, List<Compra> parceladas, BigDecimal restante, List<Previsao> proximas) {
    }

    /** apelido: só nas parcelas, o nome dado pela pessoa, ou null. */
    public record ItemDaFatura(Grupo grupo, TransacaoService.Item transacao, String apelido) {
    }

    /**
     * O período que o app inteiro mostra: uma fatura, com o que passou na conta enquanto ela juntava compras.
     * Sem nenhuma fatura do banco, é o mês do calendário, e totalDaFatura fica null.
     */
    public record Ciclo(String mes, LocalDate inicio, LocalDate fim, LocalDate vencimento, boolean aberta,
                        BigDecimal totalDaFatura, Predicate<Transacao> contem) {
    }

    /** Uma fatura e o critério que diz quais lançamentos são dela. */
    private record Periodo(String mes, LocalDate vencimento, boolean aberta, BigDecimal totalDoBanco, BigDecimal pagoNoBanco,
                           Predicate<Transacao> contem, Predicate<Transacao> paga) {
    }

    private final TransacaoRepository transacoes;
    private final FaturaRepository faturas;
    private final CartaoRepository cartoes;
    private final ApelidoRepository apelidos;

    public FaturaService(TransacaoRepository transacoes, FaturaRepository faturas, CartaoRepository cartoes,
                         ApelidoRepository apelidos) {
        this.transacoes = transacoes;
        this.faturas = faturas;
        this.cartoes = cartoes;
        this.apelidos = apelidos;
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
        Map<YearMonth, List<ParcelaPrevista>> porFatura = distribuir(parceladas, fechamento, atual,
            apelidos.findAll());
        BigDecimal previsto = somarParcelas(porFatura.getOrDefault(atual, List.of()));

        List<Resumo> resumos = periodos(doCartao, fechadas).stream()
            .map(p -> resumir(p, tudo, p.aberta() ? previsto : BigDecimal.ZERO))
            .collect(Collectors.toCollection(ArrayList::new));
        if (!fechadas.isEmpty()) {
            conferir(resumos, tudo, corte(doCartao, fechadas.getFirst()));
        }
        return new Painel(resumos, parceladas,
            parceladas.stream().map(Compra::restante).reduce(BigDecimal.ZERO, BigDecimal::add),
            porFatura.entrySet().stream().filter(e -> e.getKey().isAfter(atual))
                .map(e -> new Previsao(e.getKey().toString(), somarParcelas(e.getValue()),
                    e.getValue().stream().sorted(Comparator.comparing(ParcelaPrevista::valor).reversed()).toList()))
                .toList());
    }

    @Transactional(readOnly = true)
    public List<ItemDaFatura> itens(String mes) {
        List<Transacao> tudo = doCartao(LocalDate.now());
        Periodo periodo = periodos(semPagamentos(tudo), faturas.findAllByOrderByVencimentoDesc()).stream()
            .filter(p -> p.mes().equals(mes)).findFirst()
            .orElseThrow(() -> new NoSuchElementException("Esta fatura não existe mais. Atualize a página."));
        List<Apelido> dados = apelidos.findAll();
        return tudo.stream().filter(t -> ehPagamento(t) ? periodo.paga().test(t) : periodo.contem().test(t))
            .map(t -> new ItemDaFatura(grupo(t), TransacaoService.Item.de(t), apelido(dados, t.getDescricao(),
                Parcelamentos.totalDeParcelas(t.getTotalParcelas(), t.getDescricao()), t.getValor().abs())))
            .toList();
    }

    /** Em branco, volta ao nome que veio do banco. */
    @Transactional
    public void nomearCompra(String descricao, int totalParcelas, BigDecimal valor, String texto) {
        apelidos.deleteAll(apelidos.findAll().stream().filter(a -> a.serveEm(descricao, totalParcelas, valor)).toList());
        String limpo = texto == null ? "" : texto.strip();
        if (!limpo.isEmpty()) {
            apelidos.save(new Apelido(descricao, totalParcelas, valor, limpo.substring(0, Math.min(limpo.length(), 80))));
        }
    }

    private static String apelido(List<Apelido> apelidos, String descricao, Integer total, BigDecimal valor) {
        return apelidos.stream().filter(a -> a.serveEm(descricao, total, valor)).map(Apelido::getTexto).findFirst()
            .orElse(null);
    }

    /** Do mais novo para o mais antigo; vazio enquanto não há lançamentos. */
    @Transactional(readOnly = true)
    public List<Ciclo> ciclos() {
        List<Fatura> fechadas = faturas.findAllByOrderByVencimentoDesc();
        if (fechadas.isEmpty()) {
            return mesesDoCalendario();
        }
        Map<String, BigDecimal> totais = painel().faturas().stream()
            .collect(Collectors.toMap(Resumo::mes, Resumo::total, (a, b) -> a));
        List<Periodo> periodos = periodos(semPagamentos(doCartao(LocalDate.now())), fechadas);
        List<Ciclo> ciclos = new ArrayList<>();
        for (int i = 0; i < periodos.size(); i++) {
            Periodo p = periodos.get(i);
            LocalDate fecha = i == 0 ? fechadas.getFirst().getFechamento().plusMonths(1)
                : fechadas.get(i - 1).getFechamento();
            LocalDate inicio = i < fechadas.size() ? fechadas.get(i).getFechamento() : fecha.minusMonths(1);
            ciclos.add(new Ciclo(p.mes(), inicio, fecha.minusDays(1),
                p.vencimento() == null ? proximoVencimento(fechadas) : p.vencimento(), p.aberta(), totais.get(p.mes()),
                t -> t.getConta() == Conta.CARTAO_CREDITO && !ehPagamento(t) ? p.contem().test(t)
                    : !t.getData().isBefore(inicio) && t.getData().isBefore(fecha)));
        }
        return ciclos;
    }

    private List<Ciclo> mesesDoCalendario() {
        YearMonth primeiro = transacoes.findFirstByOrderByDataAsc().map(t -> YearMonth.from(t.getData())).orElse(null);
        YearMonth ultimo = transacoes.findFirstByOrderByDataDesc().map(t -> YearMonth.from(t.getData())).orElse(null);
        List<Ciclo> meses = new ArrayList<>();
        for (YearMonth m = ultimo; m != null && !m.isBefore(primeiro); m = m.minusMonths(1)) {
            YearMonth mes = m;
            meses.add(new Ciclo(mes.toString(), mes.atDay(1), mes.atEndOfMonth(), null, mes.equals(YearMonth.now()), null,
                t -> YearMonth.from(t.getData()).equals(mes)));
        }
        return meses;
    }

    /** Fim de semana e feriado só empurram o vencimento para frente, então o menor dia recente é o combinado. */
    private static LocalDate proximoVencimento(List<Fatura> fechadas) {
        YearMonth mes = YearMonth.from(fechadas.getFirst().getVencimento()).plusMonths(1);
        int dia = fechadas.stream().limit(6).mapToInt(f -> f.getVencimento().getDayOfMonth()).min().orElseThrow();
        return mes.atDay(Math.min(dia, mes.lengthOfMonth()));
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
                .forEach(mes -> periodos.add(new Periodo(mes.toString(), null, mes.equals(atual), null, null,
                    t -> YearMonth.from(t.getData()).equals(mes), t -> YearMonth.from(t.getData()).equals(mes))));
            return periodos;
        }
        Fatura ultima = fechadas.getFirst();
        LocalDate corte = corte(doCartao, ultima);
        // Pendente e sem fatura ainda vai ser cobrado, por mais antigo que seja
        periodos.add(new Periodo(YearMonth.from(ultima.getVencimento()).plusMonths(1).toString(), null, true, null, null,
            t -> t.getFatura() == null && (t.isPendente() || !t.getData().isBefore(corte)), t -> false));
        LocalDate fechamentoSeguinte = LocalDate.MAX;
        for (Fatura f : fechadas) {
            LocalDate fechamento = corte(doCartao, f);
            LocalDate ate = fechamentoSeguinte;
            periodos.add(new Periodo(YearMonth.from(f.getVencimento()).toString(), f.getVencimento(), false,
                f.getTotal(), f.getPago(), t -> f.getVencimento().equals(t.getFatura()),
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

    private static BigDecimal somarParcelas(List<ParcelaPrevista> parcelas) {
        return parcelas.stream().map(ParcelaPrevista::valor).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static Map<YearMonth, List<ParcelaPrevista>> distribuir(List<Compra> parceladas, LocalDate fechamento,
                                                                    YearMonth atual, List<Apelido> apelidos) {
        Map<YearMonth, List<ParcelaPrevista>> porFatura = new TreeMap<>();
        for (Compra compra : parceladas) {
            String apelido = apelido(apelidos, compra.nome(), compra.total(), compra.valor());
            for (int i = 1; i <= compra.faltam(); i++) {
                LocalDate data = compra.ultima().plusMonths(i);
                int adiante = 0;
                while (data.isAfter(fechamento.plusMonths(adiante))) {
                    adiante++;
                }
                porFatura.computeIfAbsent(atual.plusMonths(adiante), m -> new ArrayList<>())
                    .add(new ParcelaPrevista(compra.nome(), compra.parcela() + i, compra.total(), compra.valor(),
                        apelido));
            }
        }
        return porFatura;
    }

    /**
     * Fecha a conta da fatura aberta (a primeira) com o limite que o banco diz estar tomado. O que sobrar é
     * compra que já está na fatura do Nubank, mas que ele ainda não enviou, e por isso entra no total. Também separa o que foi pago além da fatura fechada.
     */
    private void conferir(List<Resumo> resumos, List<Transacao> tudo, LocalDate corte) {
        Resumo aberta = resumos.get(0);
        Resumo fechada = resumos.get(1);
        BigDecimal pagoDesdeOCorte = tudo.stream().filter(t -> ehPagamento(t) && t.getData().isAfter(corte))
            .map(Transacao::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal adiantado = pagoDesdeOCorte.subtract(fechada.total()).max(BigDecimal.ZERO);
        BigDecimal semDetalhe = BigDecimal.ZERO;
        List<Cartao> conhecidos = cartoes.findAll();
        // Com mais de um cartão não dá para saber de qual é cada compra
        if (conhecidos.size() == 1 && conhecidos.getFirst().getUsado() != null
            && conhecidos.getFirst().getParcelasFuturas() != null) {
            Cartao c = conhecidos.getFirst();
            List<Transacao> provisorias = tudo.stream().filter(Transacao::isProvisorio).toList();
            // O que foi lançado depois do último envio do banco ainda não está no limite que ele informou
            BigDecimal depoisDoEnvio = somar(provisorias.stream().filter(t -> !jaEstaNoLimite(t, c)));
            BigDecimal antesDoEnvio = somar(provisorias.stream().filter(t -> jaEstaNoLimite(t, c)));
            // Só fica negativo se um provisório foi cancelado ou veio com outro valor: quem manda é o banco
            semDetalhe = c.getUsado().subtract(c.getParcelasFuturas()).subtract(fechada.falta()).add(adiantado)
                .subtract(aberta.total().subtract(depoisDoEnvio)).max(antesDoEnvio.negate());
        }
        resumos.set(0, new Resumo(aberta.mes(), aberta.vencimento(), true, aberta.total().add(semDetalhe), aberta.parcelas(),
            aberta.compras(), aberta.pix(), aberta.ajustes(), adiantado, aberta.falta(), aberta.previsto(), semDetalhe,
            aberta.variaveis(), aberta.partes()));
    }

    private static boolean jaEstaNoLimite(Transacao t, Cartao c) {
        return t.getCriadoEm() != null && c.getAtualizadoEm() != null && t.getCriadoEm().isBefore(c.getAtualizadoEm());
    }

    private static BigDecimal somar(Stream<Transacao> saidas) {
        return saidas.map(t -> t.getValor().negate()).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static Resumo resumir(Periodo periodo, List<Transacao> tudo, BigDecimal previsto) {
        BigDecimal pago = periodo.pagoNoBanco() != null ? periodo.pagoNoBanco() : tudo.stream().filter(t -> ehPagamento(t) && periodo.paga().test(t))
            .map(Transacao::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Parte> partes = new ArrayList<>();
        semPagamentos(tudo).stream().filter(periodo.contem())
            .collect(Collectors.groupingBy(FaturaService::grupo, Collectors.groupingBy(
                t -> grupo(t) == Grupo.COMPRA ? Optional.of(t.getCategoria()) : Optional.<Categoria>empty(),
                Collectors.reducing(BigDecimal.ZERO, t -> t.getValor().negate(), BigDecimal::add))))
            .forEach((grupo, porCategoria) -> porCategoria.forEach(
                (categoria, valor) -> partes.add(new Parte(grupo, categoria.orElse(null), valor))));
        partes.sort(Comparator.comparing(Parte::total).reversed());
        Map<Grupo, BigDecimal> somas = partes.stream()
            .collect(Collectors.groupingBy(Parte::grupo, Collectors.reducing(BigDecimal.ZERO, Parte::total, BigDecimal::add)));
        BigDecimal parcelas = somas.getOrDefault(Grupo.PARCELA, BigDecimal.ZERO);
        BigDecimal compras = somas.getOrDefault(Grupo.COMPRA, BigDecimal.ZERO);
        BigDecimal pix = somas.getOrDefault(Grupo.PIX, BigDecimal.ZERO);
        BigDecimal variaveis = somas.getOrDefault(Grupo.VARIAVEL, BigDecimal.ZERO);
        BigDecimal soma = parcelas.add(compras).add(variaveis).add(pix);
        BigDecimal total = periodo.totalDoBanco() == null ? soma : periodo.totalDoBanco();
        return new Resumo(periodo.mes(), periodo.vencimento(), periodo.aberta(), total, parcelas, compras, pix,
            total.subtract(soma), pago,
            periodo.totalDoBanco() == null ? BigDecimal.ZERO : total.subtract(pago).max(BigDecimal.ZERO), previsto,
            BigDecimal.ZERO, variaveis, partes);
    }

    private static Grupo grupo(Transacao t) {
        if (ehPagamento(t)) {
            return Grupo.PAGAMENTO;
        }
        if (t.getCategoria() == Categoria.PIX_CREDITO) {
            return Grupo.PIX;
        }
        if (Parcelamentos.ehParcela(t.getTotalParcelas(), t.getDescricao())) {
            return Grupo.PARCELA;
        }
        // Comida, corridas e assinaturas têm total próprio, seja qual for a forma de pagar
        boolean temTotalProprio = Categorizador.acompanhadas().contains(t.getCategoria())
            || t.getCategoria() == Categoria.ASSINATURAS;
        return t.isVariavel() && !temTotalProprio ? Grupo.VARIAVEL : Grupo.COMPRA;
    }
}
