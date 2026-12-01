package dev.alisonsantos.appgastos.contafixa;

import dev.alisonsantos.appgastos.pessoa.Pessoa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** "Esta pessoa pode ver este grupo de contas fixas." */
@Entity
@Table(name = "grupo_visivel")
public class GrupoVisivel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "grupo", nullable = false, length = 60)
    private String grupo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pessoa_id", nullable = false)
    private Pessoa pessoa;

    protected GrupoVisivel() {
    }

    public GrupoVisivel(String grupo, Pessoa pessoa) {
        this.grupo = grupo;
        this.pessoa = pessoa;
    }

    public Long getId() {
        return id;
    }

    public String getGrupo() {
        return grupo;
    }

    public Pessoa getPessoa() {
        return pessoa;
    }
}
