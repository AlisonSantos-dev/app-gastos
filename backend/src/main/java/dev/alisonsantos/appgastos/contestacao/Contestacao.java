package dev.alisonsantos.appgastos.contestacao;

import dev.alisonsantos.appgastos.comum.RegraNegocioException;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * "Não é minha": um membro contestando uma compra do mês publicado dele.
 */
@Entity
@Table(name = "contestacao")
public class Contestacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pessoa_id", nullable = false)
    private Pessoa pessoa;

    @Column(name = "competencia", nullable = false)
    private LocalDate competencia;

    @Column(name = "transacao_id", nullable = false)
    private Long transacaoId;

    /** Cópia da linha contestada, como estava no mês publicado. */
    @Column(name = "descricao", nullable = false, length = 255)
    private String descricao;

    @Column(name = "valor", nullable = false, precision = 14, scale = 2)
    private BigDecimal valor;

    @Column(name = "motivo", length = 255)
    private String motivo;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private StatusContestacao status = StatusContestacao.ABERTA;

    @Column(name = "resposta", length = 255)
    private String resposta;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "resolvido_em")
    private Instant resolvidoEm;

    protected Contestacao() {
    }

    public Contestacao(Pessoa pessoa, YearMonth competencia, Long transacaoId, String descricao,
                       BigDecimal valor, String motivo) {
        this.pessoa = pessoa;
        this.competencia = competencia.atDay(1);
        this.transacaoId = transacaoId;
        this.descricao = descricao;
        this.valor = valor;
        this.motivo = motivo;
    }

    @PrePersist
    protected void aoCriar() {
        this.criadoEm = Instant.now();
    }

    /** O administrador responde: aceita (não era dela) ou recusa (era dela mesmo). */
    public void resolver(boolean aceita, String resposta) {
        if (status != StatusContestacao.ABERTA) {
            throw new RegraNegocioException("Esta contestação já foi respondida.");
        }
        this.status = aceita ? StatusContestacao.ACEITA : StatusContestacao.RECUSADA;
        this.resposta = resposta;
        this.resolvidoEm = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Pessoa getPessoa() {
        return pessoa;
    }

    public YearMonth getCompetencia() {
        return YearMonth.from(competencia);
    }

    public Long getTransacaoId() {
        return transacaoId;
    }

    public String getDescricao() {
        return descricao;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public String getMotivo() {
        return motivo;
    }

    public StatusContestacao getStatus() {
        return status;
    }

    public String getResposta() {
        return resposta;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getResolvidoEm() {
        return resolvidoEm;
    }
}
