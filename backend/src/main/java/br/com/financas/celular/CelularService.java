package br.com.financas.celular;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.financas.categoria.Categoria;
import br.com.financas.categoria.Categorizador;
import br.com.financas.extrato.Conta;
import br.com.financas.extrato.Lancamento;
import br.com.financas.transacao.Origem;
import br.com.financas.transacao.RegraRepository;
import br.com.financas.transacao.Transacao;
import br.com.financas.transacao.TransacaoRepository;

/** Lançamentos feitos na hora, que valem até o banco enviar a versão oficial (ver ImportacaoService). */
@Service
public class CelularService {

    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");
    private static final Duration REPETICAO = Duration.ofMinutes(1);
    private static final int TAMANHO_DO_NOME = 120;

    public enum Meio { CARTAO, PIX, DEBITO }

    /** usadaEm é null enquanto o iPhone não enviou nenhuma compra. */
    public record Situacao(boolean ligado, Instant criadaEm, Instant usadaEm) {
    }

    private final ChaveDoIphoneRepository chaves;
    private final TransacaoRepository transacoes;
    private final RegraRepository regras;

    public CelularService(ChaveDoIphoneRepository chaves, TransacaoRepository transacoes, RegraRepository regras) {
        this.chaves = chaves;
        this.transacoes = transacoes;
        this.regras = regras;
    }

    @Transactional(readOnly = true)
    public Situacao situacao() {
        return chaves.findById(ChaveDoIphone.ID)
            .map(c -> new Situacao(true, c.getCriadaEm(), c.getUsadaEm()))
            .orElse(new Situacao(false, null, null));
    }

    /** Uma chave nova invalida a anterior. */
    @Transactional
    public String criarChave() {
        byte[] sorteio = new byte[32];
        new SecureRandom().nextBytes(sorteio);
        String chave = Base64.getUrlEncoder().withoutPadding().encodeToString(sorteio);
        chaves.save(new ChaveDoIphone(resumir(chave)));
        return chave;
    }

    @Transactional
    public void desligar() {
        chaves.deleteAll(chaves.findAll());
    }

    /** Devolve a frase que o iPhone pode mostrar. Não revela nada além do que ele mesmo enviou. */
    @Transactional
    public String compraDoApplePay(String chave, String valor, String loja) {
        ChaveDoIphone guardada = chaves.findById(ChaveDoIphone.ID).orElseThrow(ChaveRecusadaException::new);
        if (chave == null || !MessageDigest.isEqual(resumir(chave.strip()).getBytes(StandardCharsets.US_ASCII),
            guardada.getResumo().getBytes(StandardCharsets.US_ASCII))) {
            throw new ChaveRecusadaException();
        }
        BigDecimal reais = ValorEmReais.ler(valor);
        String nome = loja == null || loja.isBlank() ? "Compra com Apple Pay" : cortar(loja);
        guardada.usar();
        if (!acabouDeEntrar(reais, nome)) {
            gravar(Conta.CARTAO_CREDITO, reais, nome, true);
        }
        return "Lançado: R$ " + reais.toPlainString().replace('.', ',') + " em " + nome;
    }

    @Transactional
    public void lancar(String valor, String nome, Meio meio) {
        if (nome == null || nome.isBlank() || meio == null) {
            throw new IllegalArgumentException("Informe onde foi o gasto.");
        }
        String descricao = meio == Meio.PIX ? "Pix enviado - " + cortar(nome) : cortar(nome);
        gravar(meio == Meio.CARTAO ? Conta.CARTAO_CREDITO : Conta.CONTA_CORRENTE, ValorEmReais.ler(valor), descricao,
            false);
    }

    /** Só apaga provisórios: o que veio do banco continua lá. */
    @Transactional
    public void remover(Long id) {
        Transacao t = transacoes.findById(id).filter(Transacao::isProvisorio)
            .orElseThrow(() -> new NoSuchElementException("O Nubank já confirmou este lançamento. Atualize a página."));
        transacoes.deleteAll(List.of(t));
    }

    private void gravar(Conta conta, BigDecimal valor, String descricao, boolean variavel) {
        var lancamento = new Lancamento(conta, LocalDate.now(BRASILIA), valor.negate(), descricao, null, false, true,
            null, null);
        Categoria categoria = regras.findById(Categorizador.estabelecimento(descricao))
            .map(r -> r.getCategoria()).orElseGet(() -> Categorizador.sugerir(lancamento));
        byte[] sorteio = new byte[16];
        new SecureRandom().nextBytes(sorteio);
        var nova = new Transacao("celular-" + HexFormat.of().formatHex(sorteio), lancamento, categoria, Origem.CELULAR);
        nova.marcarVariavel(variavel);
        transacoes.save(nova);
    }

    /** O atalho pode disparar duas vezes para o mesmo pagamento. */
    private boolean acabouDeEntrar(BigDecimal valor, String nome) {
        Instant limite = Instant.now().minus(REPETICAO);
        return transacoes.findByOrigem(Origem.CELULAR.name()).stream()
            .anyMatch(t -> t.getCriadoEm().isAfter(limite) && t.getDescricao().equals(nome)
                && t.getValor().negate().compareTo(valor) == 0);
    }

    private static String cortar(String nome) {
        String limpo = nome.strip();
        return limpo.substring(0, Math.min(limpo.length(), TAMANHO_DO_NOME));
    }

    private static String resumir(String chave) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(chave.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
