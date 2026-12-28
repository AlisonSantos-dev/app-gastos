package dev.alisonsantos.appgastos.usuario;

import dev.alisonsantos.appgastos.acesso.PerfilAcesso;
import dev.alisonsantos.appgastos.acesso.Permissao;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Locale;

/**
 * Quem pode entrar no app.
 *
 * A senha nunca é guardada: só o hash (BCrypt). Para conferir uma senha,
 * o BCrypt calcula o hash dela de novo e compara.
 */
@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Sempre em minúsculas (ver normalizarEmail). */
    @Column(name = "email", nullable = false, length = 150)
    private String email;

    @Column(name = "senha_hash", nullable = false, length = 100)
    private String senhaHash;

    /** O perfil de acesso: o que este usuário pode fazer (exatamente um). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "perfil_acesso_id", nullable = false)
    private PerfilAcesso perfil;

    /** A pessoa que este usuário representa (obrigatória para perfil sem DADOS_FAMILIA_VER). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pessoa_id")
    private Pessoa pessoa;

    @Column(name = "ativo", nullable = false)
    private boolean ativo = true;

    @Column(name = "ultimo_acesso")
    private Instant ultimoAcesso;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected Usuario() {
    }

    public Usuario(String email, String senhaHash, PerfilAcesso perfil, Pessoa pessoa) {
        this.email = normalizarEmail(email);
        this.senhaHash = senhaHash;
        this.perfil = perfil;
        this.pessoa = pessoa;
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

    /** E-mail sem espaços e em minúsculas: "Alison@Gmail.com " e "alison@gmail.com" são o mesmo. */
    public static String normalizarEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    /** O e-mail é o login: sempre guardado normalizado (minúsculas, sem espaços). */
    public void trocarEmail(String novoEmail) {
        this.email = normalizarEmail(novoEmail);
    }

    public void trocarSenha(String novoHash) {
        this.senhaHash = novoHash;
    }

    public void registrarAcesso() {
        this.ultimoAcesso = Instant.now();
    }

    public void trocarPerfil(PerfilAcesso novoPerfil) {
        this.perfil = novoPerfil;
    }

    /** O usuário pode ver os dados de todas as pessoas (e não só os da própria pessoa)? */
    public boolean veFamilia() {
        return perfil.tem(Permissao.DADOS_FAMILIA_VER);
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public PerfilAcesso getPerfil() {
        return perfil;
    }

    public Pessoa getPessoa() {
        return pessoa;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public Instant getUltimoAcesso() {
        return ultimoAcesso;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        Usuario outro = (Usuario) o;
        return id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
