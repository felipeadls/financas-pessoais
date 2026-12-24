package br.com.financas.transacao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.financas.categoria.Categoria;
import br.com.financas.categoria.Categorizador;
import br.com.financas.extrato.ChaveUnica;
import br.com.financas.extrato.Conta;
import br.com.financas.extrato.Lancamento;

@Service
public class ImportacaoService {

    public record Resultado(int novas, int repetidas, String ultimoMes) {
    }

    private static final Set<Categoria> AUTOMATICAS =
        Set.of(Categoria.PIX, Categoria.OUTRAS_ENTRADAS, Categoria.OUTROS);

    private static final Set<Categoria> REVISAVEIS = Set.of(Categoria.OUTROS, Categoria.PIX, Categoria.COMPRAS);

    private static final Set<Categoria> ONDE_FICAVAM =
        Set.of(Categoria.RESTAURANTES, Categoria.TRANSPORTE, Categoria.PIX, Categoria.OUTROS);

    // Do pagamento até o banco enviar podem passar alguns dias, e a data oficial pode ser a do processamento
    private static final int DIAS_ANTES = 1;
    private static final int DIAS_DEPOIS = 7;

    private final TransacaoRepository transacoes;
    private final RegraRepository regras;

    public ImportacaoService(TransacaoRepository transacoes, RegraRepository regras) {
        this.transacoes = transacoes;
        this.regras = regras;
    }

    /**
     * Grava o que ainda não existe. A mesma compra pode vir com descrições diferentes no arquivo e na
     * Pluggy; por isso, entre origens, também conta como repetida a que tem mesma conta, data e valor.
     */
    @Transactional
    public Resultado importar(List<Lancamento> lancamentos, Origem origem) {
        List<String> chaves = ChaveUnica.gerar(lancamentos);
        Set<String> existentes = transacoes.chavesExistentes(chaves);
        Map<String, Integer> deOutraOrigem = contarDeOutraOrigem(lancamentos, chaves, origem);
        Map<String, Categoria> aprendidas = regras.findAll().stream()
            .collect(Collectors.toMap(Regra::getEstabelecimento, Regra::getCategoria));

        Map<String, Deque<Transacao>> deixadas = Map.of();
        if (origem == Origem.PLUGGY) {
            atualizarExistentes(lancamentos, chaves, aprendidas);
            deixadas = retirarPendentesSubstituidos(lancamentos, Set.copyOf(chaves));
        }

        List<Transacao> provisorias = new ArrayList<>(transacoes.findByOrigem(Origem.CELULAR.name()));
        List<Transacao> confirmadas = new ArrayList<>();
        List<Transacao> novas = new ArrayList<>();
        for (int i = 0; i < lancamentos.size(); i++) {
            if (existentes.contains(chaves.get(i))) {
                continue;
            }
            Lancamento lancamento = lancamentos.get(i);
            String semelhanca = semelhanca(lancamento.conta(), lancamento.data(), lancamento.valor());
            if (deOutraOrigem.getOrDefault(semelhanca, 0) > 0) {
                deOutraOrigem.merge(semelhanca, -1, Integer::sum);
                continue;
            }
            Categoria aprendida = aprendidas.get(Categorizador.estabelecimento(lancamento.descricao()));
            Deque<Transacao> retiradas = deixadas.get(lancamento.conta() + "|" + lancamento.valor());
            Transacao anterior = retiradas == null ? null : retiradas.poll(); // null quando já foram todas usadas
            boolean herdaCategoria = anterior != null;
            if (anterior == null) {
                anterior = provisorias.stream().filter(p -> confirma(lancamento, p))
                    .min(Comparator.comparing(p -> Math.abs(ChronoUnit.DAYS.between(p.getData(), lancamento.data()))))
                    .orElse(null);
                if (anterior != null) {
                    provisorias.remove(anterior);
                    confirmadas.add(anterior);
                    herdaCategoria = anterior.getCategoria() != sugestaoInicial(anterior);
                }
            }
            Categoria categoria = aprendida != null ? aprendida
                : herdaCategoria ? anterior.getCategoria() : Categorizador.sugerir(lancamento);
            Transacao nova = new Transacao(chaves.get(i), lancamento, categoria, origem);
            if (anterior != null) {
                nova.identificar(anterior.getAnotacao(), anterior.getPessoa(), anterior.getFonte());
                nova.marcarVariavel(anterior.isVariavel());
            }
            novas.add(nova);
        }
        transacoes.deleteAll(confirmadas);
        transacoes.saveAll(novas);

        LocalDate ultima = lancamentos.stream().map(Lancamento::data).max(LocalDate::compareTo).orElseThrow();
        return new Resultado(novas.size(), lancamentos.size() - novas.size(), YearMonth.from(ultima).toString());
    }

    /**
     * Leva o histórico de iFood, 99Food, 99 e Uber para as categorias próprias, criadas depois. Roda uma vez, para
     * não desfazer escolhas futuras, e só mexe no que ainda está na categoria em que essas lojas caíam antes.
     *
     * @return quantos lançamentos cada categoria tem agora
     */
    @Transactional
    public Map<Categoria, Long> separarAcompanhadas() {
        Set<String> comRegra = regras.findAll().stream().map(Regra::getEstabelecimento).collect(Collectors.toSet());
        List<Transacao> todas = transacoes.findAll();
        for (Transacao t : todas) {
            Categoria sugerida = sugestaoInicial(t);
            if (Categorizador.acompanhadas().contains(sugerida) && ONDE_FICAVAM.contains(t.getCategoria())
                && !comRegra.contains(t.getEstabelecimento())) {
                t.mudarCategoria(sugerida);
            }
        }
        return todas.stream().map(Transacao::getCategoria).filter(Categorizador.acompanhadas()::contains)
            .collect(Collectors.groupingBy(c -> c, Collectors.counting()));
    }

    /** O lançamento do banco é a versão oficial deste provisório? Compra parcelada chega só com a primeira parcela. */
    static boolean confirma(Lancamento oficial, Transacao provisorio) {
        long dias = ChronoUnit.DAYS.between(provisorio.getData(), oficial.data());
        if (oficial.conta() != provisorio.getConta() || dias < -DIAS_ANTES || dias > DIAS_DEPOIS) {
            return false;
        }
        if (oficial.valor().compareTo(provisorio.getValor()) == 0) {
            return true;
        }
        if (oficial.totalParcelas() == null || oficial.totalParcelas() < 2 || !Integer.valueOf(1).equals(oficial.parcela())) {
            return false;
        }
        BigDecimal parcelas = BigDecimal.valueOf(oficial.totalParcelas());
        BigDecimal diferenca = oficial.valor().multiply(parcelas).subtract(provisorio.getValor()).abs();
        return diferenca.compareTo(parcelas.movePointLeft(2)) <= 0; // um centavo de arredondamento por parcela
    }

    private static Categoria sugestaoInicial(Transacao t) {
        return Categorizador.sugerir(new Lancamento(t.getConta(), t.getData(), t.getValor(), t.getDescricao(), null));
    }

    /**
     * Completa o que já estava gravado: pendente que foi confirmado, número da parcela e transferência que o
     * banco passou a identificar como entre contas da mesma pessoa. Categorias escolhidas pelo usuário não mudam.
     */
    private void atualizarExistentes(List<Lancamento> lancamentos, List<String> chaves,
                                     Map<String, Categoria> aprendidas) {
        Map<String, Lancamento> porChave = new HashMap<>();
        for (int i = 0; i < chaves.size(); i++) {
            porChave.put(chaves.get(i), lancamentos.get(i));
        }
        for (Transacao t : transacoes.findByChaveIn(chaves)) {
            Lancamento lancamento = porChave.get(t.getChave());
            if (t.getOrigem() == Origem.PLUGGY) {
                t.atualizar(lancamento);
            }
            if (lancamento.proprio() && AUTOMATICAS.contains(t.getCategoria())
                && !aprendidas.containsKey(t.getEstabelecimento())) {
                t.mudarCategoria(Categoria.ENTRE_CONTAS);
            } else if (REVISAVEIS.contains(t.getCategoria()) && !aprendidas.containsKey(t.getEstabelecimento())) {
                // As regras de fábrica melhoram com o tempo; quem estava sem categoria aproveita
                Categoria sugerida = Categorizador.sugerir(lancamento);
                if (t.getCategoria() == Categoria.OUTROS || sugerida == Categoria.ASSINATURAS) {
                    t.mudarCategoria(sugerida);
                }
            }
        }
    }

    /**
     * Ao confirmar uma compra, o banco pode mudar a data ou a descrição, e ela chega como se fosse outra.
     * Retira os pendentes que sumiram para a compra não contar duas vezes e os devolve, por conta e valor,
     * para a versão confirmada herdar a categoria e a identificação.
     */
    private Map<String, Deque<Transacao>> retirarPendentesSubstituidos(List<Lancamento> lancamentos,
                                                                       Set<String> chaves) {
        LocalDate inicio = lancamentos.stream().map(Lancamento::data).min(LocalDate::compareTo).orElseThrow();
        Set<Conta> contasLidas = lancamentos.stream().map(Lancamento::conta).collect(Collectors.toSet());
        List<Transacao> sumiram = transacoes.findByPendenteTrue().stream()
            .filter(t -> t.getOrigem() == Origem.PLUGGY && contasLidas.contains(t.getConta())
                && !t.getData().isBefore(inicio) && !chaves.contains(t.getChave()))
            .toList();
        Map<String, Deque<Transacao>> porValor = new HashMap<>();
        for (Transacao t : sumiram) {
            porValor.computeIfAbsent(t.getConta() + "|" + t.getValor(), c -> new ArrayDeque<>()).add(t);
        }
        transacoes.deleteAll(sumiram);
        return porValor;
    }

    private Map<String, Integer> contarDeOutraOrigem(List<Lancamento> lancamentos, List<String> chaves, Origem origem) {
        LocalDate inicio = lancamentos.stream().map(Lancamento::data).min(LocalDate::compareTo).orElseThrow();
        LocalDate fim = lancamentos.stream().map(Lancamento::data).max(LocalDate::compareTo).orElseThrow();
        Set<String> doLote = Set.copyOf(chaves);
        Map<String, Integer> contagem = new HashMap<>();
        transacoes.findByDataBetweenOrderByDataDescIdDesc(inicio, fim).stream()
            .filter(t -> t.getOrigem() != origem && !t.isProvisorio() && !doLote.contains(t.getChave()))
            .forEach(t -> contagem.merge(semelhanca(t.getConta(), t.getData(), t.getValor()), 1, Integer::sum));
        return contagem;
    }

    private static String semelhanca(Conta conta, LocalDate data, BigDecimal valor) {
        return conta + "|" + data + "|" + valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
