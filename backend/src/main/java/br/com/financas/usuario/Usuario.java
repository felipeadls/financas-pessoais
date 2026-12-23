package br.com.financas.usuario;

import java.time.Instant;

import org.springframework.data.domain.Persistable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

/**
 * O dono do sistema. Só existe um, sempre com o id 1: se dois cadastros chegarem juntos,
 * a chave primária recusa o segundo.
 */
@Entity
@Table(name = "usuarios")
public class Usuario implements Persistable<Long> {

    static final Long ID_DO_DONO = 1L;

    @Id
    private Long id;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false, length = 200)
    private String senhaCifrada;

    @Column(nullable = false)
    private int falhasSeguidas;

    private Instant bloqueadoAte;

    /** Faz o save() sempre inserir um cadastro novo, em vez de sobrescrever o que já existe. */
    @Transient
    private boolean novo = true;

    protected Usuario() {
    }

    Usuario(String email, String senhaCifrada) {
        this.id = ID_DO_DONO;
        this.email = email;
        this.senhaCifrada = senhaCifrada;
    }

    @PostLoad
    @PostPersist
    void marcarComoSalvo() {
        novo = false;
    }

    @Override
    public Long getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return novo;
    }

    String getEmail() {
        return email;
    }

    String getSenhaCifrada() {
        return senhaCifrada;
    }

    boolean estaBloqueado(Instant agora) {
        return bloqueadoAte != null && bloqueadoAte.isAfter(agora);
    }

    void registrarFalha(int limite, Instant bloqueio) {
        falhasSeguidas++;
        if (falhasSeguidas >= limite) {
            falhasSeguidas = 0;
            bloqueadoAte = bloqueio;
        }
    }

    void zerarFalhas() {
        falhasSeguidas = 0;
        bloqueadoAte = null;
    }
}
