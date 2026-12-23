package br.com.financas.transacao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.financas.categoria.Categoria;
import br.com.financas.categoria.Categoria.Tipo;
import br.com.financas.extrato.Conta;

@Service
public class TransacaoService {

    private static final int MESES_NO_HISTORICO = 6;

    public record Item(Long id, LocalDate data, BigDecimal valor, String descricao, Conta conta, Categoria categoria,
                       boolean pendente, Integer parcela, Integer totalParcelas,
                       String anotacao, String pessoa, String fonte) {

        public static Item de(Transacao t) {
            return new Item(t.getId(), t.getData(), t.getValor(), t.getDescricao(), t.getConta(), t.getCategoria(),
                t.isPendente(), t.getParcela(), t.getTotalParcelas(),
                t.getAnotacao(), t.getPessoa(), t.getFonte());
        }
    }

    public record GastoCategoria(Categoria categoria, BigDecimal total) {
    }

    public record GastoMes(String mes, BigDecimal total) {
    }

    /** primeiroMes e ultimoMes são null enquanto nada foi importado. */
    public record Resumo(String mes, String primeiroMes, String ultimoMes, BigDecimal entradas, BigDecimal gastos,
                         BigDecimal pixEnviado,
                         List<GastoCategoria> categorias, List<GastoMes> historico) {
    }

    /** iguais: quantos outros lançamentos são do mesmo estabelecimento. */
    public record CategoriaMudada(long iguais) {
    }

    /** Nomes já usados, para não digitar de novo. */
    public record Sugestoes(List<String> pessoas, List<String> fontes) {
    }

    private final TransacaoRepository transacoes;
    private final RegraRepository regras;

    public TransacaoService(TransacaoRepository transacoes, RegraRepository regras) {
        this.transacoes = transacoes;
        this.regras = regras;
    }

    @Transactional(readOnly = true)
    public List<Item> listar(YearMonth mes) {
        return transacoes.findByDataBetweenOrderByDataDescIdDesc(mes.atDay(1), mes.atEndOfMonth()).stream()
            .map(Item::de)
            .toList();
    }

    /** Sem mês informado, resume o mais recente que tem lançamentos. */
    @Transactional(readOnly = true)
    public Resumo resumir(YearMonth pedido) {
        YearMonth primeiro = transacoes.findFirstByOrderByDataAsc().map(t -> YearMonth.from(t.getData())).orElse(null);
        YearMonth ultimo = transacoes.findFirstByOrderByDataDesc().map(t -> YearMonth.from(t.getData())).orElse(null);
        YearMonth mes = pedido != null ? pedido : ultimo != null ? ultimo : YearMonth.now();
        YearMonth inicio = mes.minusMonths(MESES_NO_HISTORICO - 1);

        BigDecimal entradas = BigDecimal.ZERO;
        BigDecimal pixEnviado = BigDecimal.ZERO;
        Map<Categoria, BigDecimal> porCategoria = new EnumMap<>(Categoria.class);
        Map<YearMonth, BigDecimal> porMes = new HashMap<>();

        for (Transacao t : transacoes.findByDataBetweenOrderByDataDescIdDesc(inicio.atDay(1), mes.atEndOfMonth())) {
            YearMonth mesDaTransacao = YearMonth.from(t.getData());
            Categoria categoria = t.getCategoria();
            if (categoria.tipo() == Tipo.GASTO) {
                // Saída é negativa, então o gasto é o oposto; um estorno (positivo) abate o total.
                BigDecimal gasto = t.getValor().negate();
                porMes.merge(mesDaTransacao, gasto, BigDecimal::add);
                if (mesDaTransacao.equals(mes)) {
                    porCategoria.merge(categoria, gasto, BigDecimal::add);
                }
            } else if (categoria.tipo() == Tipo.ENTRADA && mesDaTransacao.equals(mes)) {
                entradas = entradas.add(t.getValor());
            } else if (categoria == Categoria.PIX && mesDaTransacao.equals(mes)) {
                pixEnviado = pixEnviado.subtract(t.getValor());
            }
        }

        List<GastoCategoria> categorias = porCategoria.entrySet().stream()
            .map(e -> new GastoCategoria(e.getKey(), e.getValue()))
            .sorted(Comparator.comparing(GastoCategoria::total).reversed())
            .toList();

        List<GastoMes> historico = new ArrayList<>();
        for (YearMonth m = inicio; !m.isAfter(mes); m = m.plusMonths(1)) {
            historico.add(new GastoMes(m.toString(), porMes.getOrDefault(m, BigDecimal.ZERO)));
        }

        return new Resumo(mes.toString(), texto(primeiro), texto(ultimo), entradas,
            porMes.getOrDefault(mes, BigDecimal.ZERO), pixEnviado, categorias, historico);
    }

    @Transactional
    public CategoriaMudada mudarCategoria(Long id, Categoria categoria) {
        Transacao transacao = buscar(id);
        transacao.mudarCategoria(categoria);
        return new CategoriaMudada(transacoes.countByEstabelecimento(transacao.getEstabelecimento()) - 1);
    }

    @Transactional
    public void identificar(Long id, String anotacao, String pessoa, String fonte) {
        buscar(id).identificar(anotacao, pessoa, fonte);
    }

    @Transactional(readOnly = true)
    public Sugestoes sugestoes() {
        return new Sugestoes(transacoes.pessoas(), transacoes.fontes());
    }

    /** Leva a categoria deste lançamento para todos do mesmo estabelecimento e memoriza para os próximos. */
    @Transactional
    public void aplicarAosIguais(Long id) {
        Transacao modelo = buscar(id);
        regras.save(new Regra(modelo.getEstabelecimento(), modelo.getCategoria()));
        transacoes.findByEstabelecimento(modelo.getEstabelecimento())
            .forEach(t -> t.mudarCategoria(modelo.getCategoria()));
    }

    private Transacao buscar(Long id) {
        return transacoes.findById(id)
            .orElseThrow(() -> new NoSuchElementException("Este lançamento não existe mais. Atualize a página."));
    }

    private static String texto(YearMonth mes) {
        return mes == null ? null : mes.toString();
    }
}
