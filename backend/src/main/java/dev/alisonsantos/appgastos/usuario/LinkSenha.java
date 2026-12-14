package dev.alisonsantos.appgastos.usuario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Um link para criar ou redefinir a senha (tabela "link_senha").
 *
 * Guarda só o HASH do código (ver CodigoSeguro). Cada link vale uma vez
 * só e tem prazo de validade.
 */
@Entity
@Table(name = "link_senha")
public class LinkSenha {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 20)
    private TipoLinkSenha tipo;

    @Column(name = "codigo_hash", nullable = false, length = 64, unique = true)
    private String codigoHash;

    @Column(name = "expira_em", nullable = false)
    private Instant expiraEm;

    @Column(name = "usado_em")
    private Instant usadoEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    protected LinkSenha() {
    }

    public LinkSenha(Usuario usuario, TipoLinkSenha tipo, String codigoHash, Instant agora) {
        this.usuario = usuario;
        this.tipo = tipo;
        this.codigoHash = codigoHash;
        this.expiraEm = agora.plus(tipo.getValidade());
    }

    @PrePersist
    protected void aoCriar() {
        this.criadoEm = Instant.now();
    }

    /** Ainda dá para usar: não foi usado e não venceu. */
    public boolean valido(Instant agora) {
        return usadoEm == null && agora.isBefore(expiraEm);
    }

    public void marcarUsado(Instant agora) {
        this.usadoEm = agora;
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public TipoLinkSenha getTipo() {
        return tipo;
    }

    public Instant getExpiraEm() {
        return expiraEm;
    }

    public Instant getUsadoEm() {
        return usadoEm;
    }
}
