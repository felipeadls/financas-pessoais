package br.com.financas.pluggy;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Resultado da última sincronização. Uma linha só, sempre com o id 1. */
@Entity
@Table(name = "sincronizacoes")
public class Sincronizacao {

    static final Long ID = 1L;

    @Id
    private Long id = ID;

    @Column(nullable = false)
    private Instant tentativaEm;

    private Instant sucessoEm;

    protected Sincronizacao() {
    }

    Sincronizacao(Instant tentativaEm, Instant sucessoEm) {
        this.tentativaEm = tentativaEm;
        this.sucessoEm = sucessoEm;
    }

    Instant getTentativaEm() {
        return tentativaEm;
    }

    Instant getSucessoEm() {
        return sucessoEm;
    }
}
