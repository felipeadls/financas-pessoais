package br.com.financas.pluggy;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import br.com.financas.extrato.Lancamento;
import br.com.financas.fatura.Cartao;
import br.com.financas.fatura.CartaoRepository;
import br.com.financas.fatura.FaturaRepository;
import br.com.financas.transacao.ImportacaoService;
import br.com.financas.transacao.Origem;

@Service
public class SincronizacaoService {

    private static final Logger log = LoggerFactory.getLogger(SincronizacaoService.class);
    private static final Duration INTERVALO_AUTOMATICO = Duration.ofMinutes(10);

    /** Aumente quando a leitura passar a extrair algo novo: a próxima busca relê os 12 meses. */
    private static final int VERSAO_DA_LEITURA = 9;

    /**
     * @param sucessoEm quando o app leu a Pluggy; null enquanto nenhuma leitura deu certo
     * @param bancoEm   quando o banco entregou à Pluggy o que foi lido; compras depois disso ainda não existem para o app
     */
    public record Situacao(boolean configurada, Instant sucessoEm, boolean vencida, Instant bancoEm) {
    }

    private final PluggyClient pluggy;
    private final ImportacaoService importacao;
    private final SincronizacaoRepository historico;
    private final CartaoRepository cartoes;
    private final FaturaRepository faturas;

    public SincronizacaoService(PluggyClient pluggy, ImportacaoService importacao, SincronizacaoRepository historico,
                                CartaoRepository cartoes, FaturaRepository faturas) {
        this.pluggy = pluggy;
        this.importacao = importacao;
        this.historico = historico;
        this.cartoes = cartoes;
        this.faturas = faturas;
    }

    public Situacao situacao() {
        var ultima = historico.findById(Sincronizacao.ID);
        boolean vencida = ultima.isEmpty()
            || ultima.get().getSucessoEm() != null && !Integer.valueOf(VERSAO_DA_LEITURA).equals(ultima.get().getVersao())
            || ultima.get().getTentativaEm().isBefore(Instant.now().minus(INTERVALO_AUTOMATICO));
        return new Situacao(pluggy.configurado(), ultima.map(Sincronizacao::getSucessoEm).orElse(null), vencida,
            cartoes.findAll().stream().map(Cartao::getAtualizadoEm).filter(Objects::nonNull)
                .min(Instant::compareTo).orElse(null));
    }

    /** Usada pelo agendamento. Não faz nada se rodou há pouco tempo. */
    public void sincronizarSeVencida() {
        Situacao atual = situacao();
        if (atual.configurada() && atual.vencida()) {
            sincronizar();
        }
    }

    /** Na primeira vez busca 12 meses; depois, 45 dias, para pegar o que o banco confirma com atraso. */
    public int sincronizar() {
        if (!pluggy.configurado()) {
            throw new IllegalStateException("A conexão com a Pluggy ainda não foi configurada.");
        }
        var ultima = historico.findById(Sincronizacao.ID);
        Instant sucessoAnterior = ultima.map(Sincronizacao::getSucessoEm).orElse(null);
        Integer versaoAnterior = ultima.map(Sincronizacao::getVersao).orElse(null);
        boolean relerTudo = sucessoAnterior == null || !Integer.valueOf(VERSAO_DA_LEITURA).equals(versaoAnterior);
        historico.save(new Sincronizacao(Instant.now(), sucessoAnterior, versaoAnterior));
        LocalDate hoje = LocalDate.now();
        LocalDate desde = relerTudo ? hoje.minusMonths(12) : hoje.minusDays(45);
        try {
            var leitura = pluggy.buscar(desde);
            List<Lancamento> lancamentos = leitura.lancamentos();
            log.info("Pluggy: {} lançamentos lidos, {} entre contas da mesma pessoa", lancamentos.size(),
                lancamentos.stream().filter(Lancamento::proprio).count());
            log.info("Pluggy: dados entregues pelo banco em {}, lançamento mais recente de {}",
                leitura.cartoes().stream().map(Cartao::getAtualizadoEm).toList(),
                lancamentos.stream().map(Lancamento::data).max(LocalDate::compareTo).orElse(null));
            int novas = lancamentos.isEmpty() ? 0 : importacao.importar(lancamentos, Origem.PLUGGY).novas();
            if (relerTudo) {
                log.info("Categorias acompanhadas: {}", importacao.separarAcompanhadas());
            }
            cartoes.saveAll(leitura.cartoes());
            faturas.saveAll(leitura.faturas());
            historico.save(new Sincronizacao(Instant.now(), Instant.now(), VERSAO_DA_LEITURA));
            return novas;
        } catch (RuntimeException e) {
            log.error("A sincronização com a Pluggy falhou", e);
            throw new IllegalStateException(
                "Não consegui buscar os dados na Pluggy. Confira as chaves, o Item ID e a conexão em meu.pluggy.ai.", e);
        }
    }
}
