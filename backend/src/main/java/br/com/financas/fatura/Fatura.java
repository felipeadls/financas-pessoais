package br.com.financas.fatura;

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

    /** Pagamentos que o próprio banco ligou a esta fatura; null quando ele não informou nenhum. */
    @Column(precision = 14, scale = 2)
    private BigDecimal pago;

    protected Fatura() {
    }

    public Fatura(String id, String cartao, LocalDate vencimento, BigDecimal total) {
        this(id, cartao, vencimento, total, null);
    }

    public Fatura(String id, String cartao, LocalDate vencimento, BigDecimal total, BigDecimal pago) {
        this.id = id;
        this.cartao = cartao;
        this.vencimento = vencimento;
        this.total = total;
        this.pago = pago;
    }

    public String getId() {
        return id;
    }

    public String getCartao() {
        return cartao;
    }

    public LocalDate getVencimento() {
        return vencimento;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public BigDecimal getPago() {
        return pago;
    }
}
