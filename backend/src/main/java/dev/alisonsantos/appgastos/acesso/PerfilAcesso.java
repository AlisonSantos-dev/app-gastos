package dev.alisonsantos.appgastos.acesso;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Um perfil de acesso: um nome e a lista de permissões que ele dá.
 * Cada usuário tem exatamente um perfil.
 *
 * As permissões são carregadas junto (EAGER): são poucas (no máximo ~20) e o
 * perfil quase sempre é lido para saber o que alguém pode fazer.
 */
@Entity
@Table(name = "perfil_acesso")
public class PerfilAcesso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nome", nullable = false, length = 60)
    private String nome;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "perfil_permissao", joinColumns = @JoinColumn(name = "perfil_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "permissao", nullable = false, length = 40)
    private Set<Permissao> permissoes = EnumSet.noneOf(Permissao.class);

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected PerfilAcesso() {
    }

    public PerfilAcesso(String nome, Set<Permissao> permissoes) {
        this.nome = nome;
        trocarPermissoes(permissoes);
    }

    @PrePersist
    protected void aoCriar() {
        Instant agora = Instant.now();
        this.criadoEm = agora;
        this.atualizadoEm = agora;
    }

    @PreUpdate
    protected void aoAtualizar() {
        this.atualizadoEm = Instant.now();
    }

    public void renomear(String novoNome) {
        this.nome = novoNome;
    }

    /** Troca a lista inteira (o que sobra no banco é exatamente o que veio). */
    public void trocarPermissoes(Set<Permissao> novas) {
        this.permissoes.clear();
        this.permissoes.addAll(novas);
        this.atualizadoEm = Instant.now();
    }

    public boolean tem(Permissao permissao) {
        return permissoes.contains(permissao);
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public Set<Permissao> getPermissoes() {
        return Collections.unmodifiableSet(permissoes);
    }
}
