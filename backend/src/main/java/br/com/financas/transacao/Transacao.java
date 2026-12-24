package br.com.financas.transacao;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import br.com.financas.categoria.Categoria;
import br.com.financas.categoria.Categorizador;
import br.com.financas.extrato.Conta;
import br.com.financas.extrato.Lancamento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "transacoes", indexes = {
    @Index(name = "idx_transacoes_data", columnList = "data"),
    @Index(name = "idx_transacoes_estabelecimento", columnList = "estabelecimento")
})
public class Transacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Ver ChaveUnica: é o que impede duplicados, inclusive no nível do banco. */
    @Column(nullable = false, unique = true, length = 64)
    private String chave;

    @Column(nullable = false)
    private LocalDate data;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, length = 500)
    private String descricao;

    @Column(nullable = false, length = 200)
    private String estabelecimento;

    // Guardados como texto para que uma categoria nova não exija alterar a coluna no banco.
    @Column(nullable = false, length = 40)
    private String conta;

    @Column(nullable = false, length = 40)
    private String categoria;

    @Column(nullable = false, length = 20)
    private String origem;

    // Nulos nas linhas gravadas antes destes campos existirem
    private Boolean pendente;

    private Integer parcela;

    private Integer totalParcelas;

    /** Vencimento da fatura fechada em que o lançamento entrou. */
    private LocalDate fatura;

    // O que só o dono sabe; a leitura do banco nunca mexe nestes três
    @Column(length = 200)
    private String anotacao;

    /** Para onde o dinheiro foi ou, numa entrada, de quem veio. */
    @Column(length = 120)
    private String pessoa;

    /** De onde saiu o dinheiro usado: salário, reserva, um serviço prestado. */
    @Column(length = 120)
    private String fonte;

    /** Compra do dia a dia: as do Apple Pay entram assim, e a pessoa pode marcar outras. Null equivale a não. */
    private Boolean variavel;

    /** Quando entrou no app; null nas linhas anteriores a este campo. */
    private Instant criadoEm;

    protected Transacao() {
    }

    public Transacao(String chave, Lancamento lancamento, Categoria categoria, Origem origem) {
        String texto = lancamento.descricao();
        this.chave = chave;
        this.data = lancamento.data();
        this.valor = lancamento.valor();
        this.descricao = texto.length() > 500 ? texto.substring(0, 500) : texto;
        this.estabelecimento = Categorizador.estabelecimento(texto);
        this.conta = lancamento.conta().name();
        this.categoria = categoria.name();
        this.origem = origem.name();
        this.criadoEm = Instant.now();
        atualizar(lancamento);
    }

    /** O que o banco pode completar depois, sem mudar qual é o lançamento. */
    public void atualizar(Lancamento lancamento) {
        this.pendente = lancamento.pendente();
        this.parcela = lancamento.parcela();
        this.totalParcelas = lancamento.totalParcelas();
        this.fatura = lancamento.fatura();
    }

    public void identificar(String anotacao, String pessoa, String fonte) {
        this.anotacao = limpar(anotacao, 200);
        this.pessoa = limpar(pessoa, 120);
        this.fonte = limpar(fonte, 120);
    }

    private static String limpar(String texto, int maximo) {
        String limpo = texto == null ? "" : texto.strip();
        return limpo.isEmpty() ? null : limpo.substring(0, Math.min(limpo.length(), maximo));
    }

    public String getAnotacao() {
        return anotacao;
    }

    public String getPessoa() {
        return pessoa;
    }

    public String getFonte() {
        return fonte;
    }

    public void marcarVariavel(boolean variavel) {
        this.variavel = variavel;
    }

    public boolean isVariavel() {
        return Boolean.TRUE.equals(variavel);
    }

    public boolean isProvisorio() {
        return getOrigem() == Origem.CELULAR;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public boolean isPendente() {
        return Boolean.TRUE.equals(pendente);
    }

    public LocalDate getFatura() {
        return fatura;
    }

    public Integer getParcela() {
        return parcela;
    }

    public Integer getTotalParcelas() {
        return totalParcelas;
    }

    public void mudarCategoria(Categoria nova) {
        this.categoria = nova.name();
    }

    public Long getId() {
        return id;
    }

    public String getChave() {
        return chave;
    }

    public Origem getOrigem() {
        return Origem.valueOf(origem);
    }

    public LocalDate getData() {
        return data;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public String getDescricao() {
        return descricao;
    }

    public String getEstabelecimento() {
        return estabelecimento;
    }

    public Conta getConta() {
        return Conta.valueOf(conta);
    }

    public Categoria getCategoria() {
        return Categoria.valueOf(categoria);
    }
}
