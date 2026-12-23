package br.com.financas.pluggy;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Fatura já fechada. O banco só informa a fatura depois do fechamento. */
@Entity
@Table(name = "faturas")
public class Fatura {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 64)
    private String cartao;

    @Column(nullable = false)
    private LocalDate vencimento;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total;

    protected Fatura() {
    }

    Fatura(String id, String cartao, LocalDate vencimento, BigDecimal total) {
        this.id = id;
        this.cartao = cartao;
        this.vencimento = vencimento;
        this.total = total;
    }

    String getId() {
        return id;
    }

    String getCartao() {
        return cartao;
    }

    LocalDate getVencimento() {
        return vencimento;
    }

    BigDecimal getTotal() {
        return total;
    }
}
