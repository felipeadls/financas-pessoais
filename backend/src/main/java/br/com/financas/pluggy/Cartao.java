package br.com.financas.pluggy;

import java.math.BigDecimal;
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

    protected Cartao() {
    }

    Cartao(String id, String nome, BigDecimal limite, BigDecimal disponivel, LocalDate vencimento) {
        this.id = id;
        this.nome = nome;
        this.limite = limite;
        this.disponivel = disponivel;
        this.vencimento = vencimento;
    }

    String getId() {
        return id;
    }

    String getNome() {
        return nome;
    }

    BigDecimal getLimite() {
        return limite;
    }

    BigDecimal getDisponivel() {
        return disponivel;
    }

    LocalDate getVencimento() {
        return vencimento;
    }
}
