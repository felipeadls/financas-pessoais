package br.com.financas.transacao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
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

        corrigirTransferenciasProprias(lancamentos, chaves, aprendidas);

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
            novas.add(new Transacao(chaves.get(i), lancamento,
                aprendida != null ? aprendida : Categorizador.sugerir(lancamento), origem));
        }
        transacoes.saveAll(novas);

        LocalDate ultima = lancamentos.stream().map(Lancamento::data).max(LocalDate::compareTo).orElseThrow();
        return new Resultado(novas.size(), lancamentos.size() - novas.size(), YearMonth.from(ultima).toString());
    }

    /**
     * Um lançamento gravado antes de o banco informar que é entre contas da mesma pessoa conta como gasto
     * ou entrada. Corrige só o que ainda está na categoria automática; escolhas do usuário não mudam.
     */
    private void corrigirTransferenciasProprias(List<Lancamento> lancamentos, List<String> chaves,
                                                Map<String, Categoria> aprendidas) {
        List<String> proprias = new ArrayList<>();
        for (int i = 0; i < lancamentos.size(); i++) {
            if (lancamentos.get(i).proprio()) {
                proprias.add(chaves.get(i));
            }
        }
        if (proprias.isEmpty()) {
            return;
        }
        transacoes.findByChaveIn(proprias).stream()
            .filter(t -> AUTOMATICAS.contains(t.getCategoria()) && !aprendidas.containsKey(t.getEstabelecimento()))
            .forEach(t -> t.mudarCategoria(Categoria.ENTRE_CONTAS));
    }

    private Map<String, Integer> contarDeOutraOrigem(List<Lancamento> lancamentos, List<String> chaves, Origem origem) {
        LocalDate inicio = lancamentos.stream().map(Lancamento::data).min(LocalDate::compareTo).orElseThrow();
        LocalDate fim = lancamentos.stream().map(Lancamento::data).max(LocalDate::compareTo).orElseThrow();
        Set<String> doLote = Set.copyOf(chaves);
        Map<String, Integer> contagem = new HashMap<>();
        transacoes.findByDataBetweenOrderByDataDescIdDesc(inicio, fim).stream()
            .filter(t -> t.getOrigem() != origem && !doLote.contains(t.getChave()))
            .forEach(t -> contagem.merge(semelhanca(t.getConta(), t.getData(), t.getValor()), 1, Integer::sum));
        return contagem;
    }

    private static String semelhanca(Conta conta, LocalDate data, BigDecimal valor) {
        return conta + "|" + data + "|" + valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
