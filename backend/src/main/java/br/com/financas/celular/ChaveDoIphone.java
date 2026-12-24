package br.com.financas.celular;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A chave que o iPhone usa para lançar compras. Só o resumo dela é guardado; o texto aparece uma vez, ao criar. */
@Entity
@Table(name = "chave_iphone")
public class ChaveDoIphone {

    static final Long ID = 1L;

    @Id
    private Long id;

    @Column(nullable = false, length = 64)
    private String resumo;

    @Column(nullable = false)
    private Instant criadaEm;

    private Instant usadaEm;

    protected ChaveDoIphone() {
    }

    ChaveDoIphone(String resumo) {
        this.id = ID;
        this.resumo = resumo;
        this.criadaEm = Instant.now();
    }

    void usar() {
        usadaEm = Instant.now();
    }

    String getResumo() {
        return resumo;
    }

    Instant getCriadaEm() {
        return criadaEm;
    }

    Instant getUsadaEm() {
        return usadaEm;
    }
}
