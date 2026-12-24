package br.com.financas.transacao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.financas.categoria.Categoria;
import br.com.financas.categoria.Categoria.Tipo;
import br.com.financas.categoria.Categorizador;
import br.com.financas.extrato.Conta;
import br.com.financas.fatura.FaturaService;
import br.com.financas.fatura.FaturaService.Ciclo;

@Service
public class TransacaoService {

    private static final int MESES_NO_HISTORICO = 6;

    public record Item(Long id, LocalDate data, BigDecimal valor, String descricao, Conta conta, Categoria categoria,
                       boolean pendente, Integer parcela, Integer totalParcelas,
                       String anotacao, String pessoa, String fonte, boolean provisorio,
                       boolean variavel) {

        public static Item de(Transacao t) {
            return new Item(t.getId(), t.getData(), t.getValor(), t.getDescricao(), t.getConta(), t.getCategoria(),
                t.isPendente(), t.getParcela(), t.getTotalParcelas(),
                t.getAnotacao(), t.getPessoa(), t.getFonte(), t.isProvisorio(), t.isVariavel());
        }
    }

    public record GastoCategoria(Categoria categoria, BigDecimal total) {
    }

    public record GastoMes(String mes, BigDecimal total) {
    }

    /**
     * @param media     por período já fechado, entre os do histórico; null quando não há nenhum
     * @param historico do mais antigo ao mais novo, terminando no período mostrado
     */
    public record Acompanhado(Categoria categoria, BigDecimal total, BigDecimal media, List<GastoMes> historico) {
    }

    /**
     * @param mes           o da fatura, que é o do vencimento; do calendário quando não há faturas
     * @param totalDaFatura null quando o período é um mês do calendário
     * @param gastos        compras do cartão e da conta, sem o que já tinha sido contado antes, como fatura parcelada
     */
    public record Resumo(String mes, String primeiroMes, String ultimoMes, LocalDate inicio, LocalDate fim,
                         LocalDate vencimento, boolean aberta, BigDecimal totalDaFatura, BigDecimal entradas,
                         BigDecimal gastos, BigDecimal pixEnviado,
                         List<GastoCategoria> categorias, List<GastoMes> historico,
                         List<Acompanhado> acompanhados) {
    }

    /** iguais: quantos outros lançamentos são do mesmo estabelecimento. */
    public record CategoriaMudada(long iguais) {
    }

    /** Nomes já usados, para não digitar de novo. */
    public record Sugestoes(List<String> pessoas, List<String> fontes) {
    }

    private final TransacaoRepository transacoes;
    private final RegraRepository regras;
    private final FaturaService faturas;

    public TransacaoService(TransacaoRepository transacoes, RegraRepository regras, FaturaService faturas) {
        this.transacoes = transacoes;
        this.regras = regras;
        this.faturas = faturas;
    }

    @Transactional(readOnly = true)
    public List<Item> listar(YearMonth mes) {
        return faturas.ciclos().stream().filter(c -> c.mes().equals(mes.toString())).findFirst()
            .map(c -> doCiclo(c).stream().map(Item::de).toList())
            .orElse(List.of());
    }

    /** Sem período informado, ou com um que não existe, resume o mais recente. */
    @Transactional(readOnly = true)
    public Resumo resumir(YearMonth pedido) {
        List<Ciclo> ciclos = faturas.ciclos();
        if (ciclos.isEmpty()) {
            return new Resumo(YearMonth.now().toString(), null, null, null, null, null, true, null, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, List.of(), List.of(), List.of());
        }
        int posicao = 0;
        for (int i = 0; i < ciclos.size(); i++) {
            if (pedido != null && ciclos.get(i).mes().equals(pedido.toString())) {
                posicao = i;
            }
        }
        Ciclo ciclo = ciclos.get(posicao);

        BigDecimal entradas = BigDecimal.ZERO;
        BigDecimal pixEnviado = BigDecimal.ZERO;
        Map<Categoria, BigDecimal> porCategoria = new EnumMap<>(Categoria.class);
        for (Transacao t : doCiclo(ciclo)) {
            Categoria categoria = t.getCategoria();
            if (categoria.tipo() == Tipo.GASTO) {
                // Saída é negativa, então o gasto é o oposto; um estorno (positivo) abate o total.
                porCategoria.merge(categoria, t.getValor().negate(), BigDecimal::add);
            } else if (categoria.tipo() == Tipo.ENTRADA) {
                entradas = entradas.add(t.getValor());
            } else if (categoria == Categoria.PIX) {
                pixEnviado = pixEnviado.subtract(t.getValor());
            }
        }
        List<GastoCategoria> categorias = porCategoria.entrySet().stream()
            .map(e -> new GastoCategoria(e.getKey(), e.getValue()))
            .sorted(Comparator.comparing(GastoCategoria::total).reversed())
            .toList();

        List<GastoMes> historico = new ArrayList<>();
        for (Ciclo c : ciclos.subList(posicao, Math.min(posicao + MESES_NO_HISTORICO, ciclos.size()))) {
            historico.addFirst(new GastoMes(c.mes(), c.totalDaFatura() != null ? c.totalDaFatura() : gastosDe(c)));
        }

        return new Resumo(ciclo.mes(), ciclos.getLast().mes(), ciclos.getFirst().mes(), ciclo.inicio(), ciclo.fim(),
            ciclo.vencimento(), ciclo.aberta(), ciclo.totalDaFatura(), entradas, gastosDe(ciclo), pixEnviado,
            categorias, historico, acompanhar(ciclos.subList(posicao, Math.min(posicao + MESES_NO_HISTORICO, ciclos.size()))));
    }

    /** Recebe os períodos do mais novo para o mais antigo. */
    private List<Acompanhado> acompanhar(List<Ciclo> ciclos) {
        Map<Categoria, List<GastoMes>> historicos = new EnumMap<>(Categoria.class);
        for (Ciclo ciclo : ciclos.reversed()) {
            Map<Categoria, BigDecimal> gastos = doCiclo(ciclo).stream()
                .filter(t -> Categorizador.acompanhadas().contains(t.getCategoria()))
                .collect(Collectors.groupingBy(Transacao::getCategoria,
                    Collectors.reducing(BigDecimal.ZERO, t -> t.getValor().negate(), BigDecimal::add)));
            for (Categoria c : Categorizador.acompanhadas()) {
                historicos.computeIfAbsent(c, x -> new ArrayList<>())
                    .add(new GastoMes(ciclo.mes(), gastos.getOrDefault(c, BigDecimal.ZERO)));
            }
        }
        // Um período em andamento puxaria a média para baixo
        Set<String> fechados = ciclos.stream().filter(c -> !c.aberta()).map(Ciclo::mes).collect(Collectors.toSet());
        return historicos.entrySet().stream().map(e -> {
            List<BigDecimal> completos = e.getValue().stream().filter(g -> fechados.contains(g.mes()))
                .map(GastoMes::total).toList();
            BigDecimal media = completos.isEmpty() ? null : completos.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(completos.size()), 2, RoundingMode.HALF_UP);
            return new Acompanhado(e.getKey(), e.getValue().getLast().total(), media, e.getValue());
        }).toList();
    }

    private BigDecimal gastosDe(Ciclo ciclo) {
        return doCiclo(ciclo).stream().filter(t -> t.getCategoria().tipo() == Tipo.GASTO)
            .map(t -> t.getValor().negate()).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** A folga nas datas existe porque o banco pode lançar numa fatura uma compra bem anterior a ela. */
    private List<Transacao> doCiclo(Ciclo ciclo) {
        return transacoes.findByDataBetweenOrderByDataDescIdDesc(ciclo.inicio().minusMonths(3), ciclo.fim().plusMonths(1))
            .stream().filter(ciclo.contem()).toList();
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

    @Transactional
    public void marcarVariavel(Long id, boolean variavel) {
        buscar(id).marcarVariavel(variavel);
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
}
