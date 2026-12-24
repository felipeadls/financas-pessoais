package br.com.financas.parcelamento;

import java.math.BigDecimal;

import br.com.financas.extrato.Texto;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** O nome que a pessoa deu a uma compra parcelada. Vale para todas as parcelas dela, inclusive as que ainda virão. */
@Entity
@Table(name = "apelidos")
public class Apelido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 500)
    private String loja;

    @Column(nullable = false)
    private Integer totalParcelas;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, length = 80)
    private String texto;

    protected Apelido() {
    }

    public Apelido(String descricao, int totalParcelas, BigDecimal valor, String texto) {
        this.loja = loja(descricao);
        this.totalParcelas = totalParcelas;
        this.valor = valor;
        this.texto = texto;
    }

    /** Mesma loja, mesmo número de parcelas e mesmo valor, com a folga dos centavos do arredondamento. */
    public boolean serveEm(String descricao, Integer total, BigDecimal valorDaParcela) {
        return totalParcelas.equals(total)
            && valor.subtract(valorDaParcela).abs().compareTo(Parcelamentos.DIFERENCA_DE_VALOR) <= 0
            && loja.equals(loja(descricao));
    }

    private static String loja(String descricao) {
        return Texto.normalizar(Parcelamentos.nome(descricao));
    }

    public String getTexto() {
        return texto;
    }
}
