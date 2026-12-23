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

    /** Versão da leitura usada; null nas linhas anteriores a este campo. */
    private Integer versao;

    protected Sincronizacao() {
    }

    Sincronizacao(Instant tentativaEm, Instant sucessoEm, Integer versao) {
        this.tentativaEm = tentativaEm;
        this.sucessoEm = sucessoEm;
        this.versao = versao;
    }

    Instant getTentativaEm() {
        return tentativaEm;
    }

    Integer getVersao() {
        return versao;
    }

    Instant getSucessoEm() {
        return sucessoEm;
    }
}
