package br.com.financas.fatura;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Última situação conhecida de um cartão. Qualquer campo além do id pode vir vazio do banco. */
@Entity
@Table(name = "cartoes")
public class Cartao {

    @Id
    @Column(length = 64)
    private String id;

    @Column(length = 200)
    private String nome;

    @Column(precision = 14, scale = 2)
    private BigDecimal limite;

    @Column(precision = 14, scale = 2)
    private BigDecimal disponivel;

    private LocalDate vencimento;

    /** Quanto do limite está tomado, segundo o banco: fatura em aberto, parcelas futuras e o que ele ainda não detalhou. */
    @Column(precision = 14, scale = 2)
    private BigDecimal usado;

    /** Parcelas que o banco já lançou com data futura. */
    @Column(precision = 14, scale = 2)
    private BigDecimal parcelasFuturas;

    /** Quando o banco entregou estes dados, que não é quando o app os buscou. */
    private Instant atualizadoEm;

    protected Cartao() {
    }

    public Cartao(String id, String nome, BigDecimal limite, BigDecimal disponivel, LocalDate vencimento,
                  BigDecimal usado, BigDecimal parcelasFuturas, Instant atualizadoEm) {
        this.id = id;
        this.nome = nome;
        this.limite = limite;
        this.disponivel = disponivel;
        this.vencimento = vencimento;
        this.usado = usado;
        this.parcelasFuturas = parcelasFuturas;
        this.atualizadoEm = atualizadoEm;
    }

    public String getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public BigDecimal getLimite() {
        return limite;
    }

    public BigDecimal getDisponivel() {
        return disponivel;
    }

    public LocalDate getVencimento() {
        return vencimento;
    }

    public BigDecimal getUsado() {
        return usado;
    }

    public BigDecimal getParcelasFuturas() {
        return parcelasFuturas;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }
}
