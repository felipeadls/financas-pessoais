package br.com.financas.transacao;

import br.com.financas.categoria.Categoria;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** O que o sistema aprendeu com uma correção: "tudo deste estabelecimento é desta categoria". */
@Entity
@Table(name = "regras")
public class Regra {

    @Id
    @Column(length = 200)
    private String estabelecimento;

    @Column(nullable = false, length = 40)
    private String categoria;

    protected Regra() {
    }

    public Regra(String estabelecimento, Categoria categoria) {
        this.estabelecimento = estabelecimento;
        this.categoria = categoria.name();
    }

    public String getEstabelecimento() {
        return estabelecimento;
    }

    public Categoria getCategoria() {
        return Categoria.valueOf(categoria);
    }
}
