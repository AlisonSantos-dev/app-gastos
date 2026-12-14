package dev.alisonsantos.appgastos.sync;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * Uma sincronização que já aconteceu (tabela "sincronizacao").
 *
 * Os erros e os avisos ficam num texto só, um por linha: é só para
 * mostrar na tela, ninguém pesquisa dentro deles.
 */
@Entity
@Table(name = "sincronizacao")
public class ExecucaoSincronizacao {

    private static final String SEPARADOR = "\n";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "origem", nullable = false, length = 10)
    private OrigemSincronizacao origem;

    @Column(name = "inicio", nullable = false)
    private Instant inicio;

    @Column(name = "fim", nullable = false)
    private Instant fim;

    @Column(name = "transacoes_novas", nullable = false)
    private int transacoesNovas;

    @Column(name = "faturas_novas", nullable = false)
    private int faturasNovas;

    @Column(name = "pendentes_substituidas", nullable = false)
    private int pendentesSubstituidas;

    @Column(name = "pendentes_removidas", nullable = false)
    private int pendentesRemovidas;

    @Column(name = "erros", columnDefinition = "TEXT")
    private String erros;

    @Column(name = "avisos", columnDefinition = "TEXT")
    private String avisos;

    protected ExecucaoSincronizacao() {
    }

    /** Monta o registro a partir do placar da sincronização. */
    public static ExecucaoSincronizacao de(ResumoSincronizacao resumo) {
        ExecucaoSincronizacao execucao = new ExecucaoSincronizacao();
        execucao.origem = resumo.getOrigem();
        execucao.inicio = resumo.getInicio();
        execucao.fim = resumo.getFim() != null ? resumo.getFim() : Instant.now();
        execucao.transacoesNovas = resumo.getTransacoesNovas();
        execucao.faturasNovas = resumo.getFaturasNovas();
        execucao.pendentesSubstituidas = resumo.getPendentesSubstituidas();
        execucao.pendentesRemovidas = resumo.getPendentesRemovidas();
        execucao.erros = juntar(resumo.getErros());
        execucao.avisos = juntar(resumo.getAvisos());
        return execucao;
    }

    private static String juntar(List<String> linhas) {
        return linhas.isEmpty() ? null : String.join(SEPARADOR, linhas);
    }

    private static List<String> separar(String texto) {
        return texto == null || texto.isBlank() ? List.of() : Arrays.asList(texto.split(SEPARADOR));
    }

    public Long getId() {
        return id;
    }

    public OrigemSincronizacao getOrigem() {
        return origem;
    }

    public Instant getInicio() {
        return inicio;
    }

    public Instant getFim() {
        return fim;
    }

    public int getTransacoesNovas() {
        return transacoesNovas;
    }

    public int getFaturasNovas() {
        return faturasNovas;
    }

    public int getPendentesSubstituidas() {
        return pendentesSubstituidas;
    }

    public int getPendentesRemovidas() {
        return pendentesRemovidas;
    }

    public List<String> getErros() {
        return separar(erros);
    }

    public List<String> getAvisos() {
        return separar(avisos);
    }
}
