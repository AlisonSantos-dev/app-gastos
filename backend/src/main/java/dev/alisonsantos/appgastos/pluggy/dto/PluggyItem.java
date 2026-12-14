package dev.alisonsantos.appgastos.pluggy.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Uma conexão com um banco na Pluggy (GET /items/{id}).
 *
 * status: como está a conexão.
 *   UPDATED            tudo certo, dados atualizados
 *   UPDATING           atualizando agora
 *   LOGIN_ERROR        o banco recusou o acesso: precisa conectar de novo
 *   OUTDATED           a última atualização falhou
 *   WAITING_USER_INPUT o banco pediu alguma confirmação sua
 *
 * lastUpdatedAt: quando a Pluggy conseguiu buscar os dados no banco pela última vez.
 * consentExpiresAt: até quando vale a autorização do Open Finance (no máximo 12 meses).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PluggyItem(
        String id,
        String status,
        String executionStatus,
        Instant lastUpdatedAt,
        Instant consentExpiresAt,
        Conector connector
) {

    /** O banco da conexão (só o nome interessa). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Conector(Long id, String name) {
    }

    /** O nome do banco, ou o id da conexão se a Pluggy não mandar o nome. */
    public String nomeDoBanco() {
        return connector != null && connector.name() != null ? connector.name() : "Conexão " + id;
    }
}
