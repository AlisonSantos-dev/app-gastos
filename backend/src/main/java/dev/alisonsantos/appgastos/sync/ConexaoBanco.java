package dev.alisonsantos.appgastos.sync;

import java.time.Instant;
import java.util.List;

/**
 * Como está a conexão com um banco na Pluggy, no momento da sincronização.
 *
 * @param banco           nome do banco (ex.: "Santander")
 * @param status          status da Pluggy (UPDATED, LOGIN_ERROR, OUTDATED...)
 * @param atualizadaEm    quando a Pluggy buscou os dados no banco pela última vez
 * @param autorizacaoAte  até quando vale a autorização do Open Finance
 * @param avisos          o que você precisa fazer (vazio = tudo certo)
 */
public record ConexaoBanco(
        String banco,
        String status,
        Instant atualizadaEm,
        Instant autorizacaoAte,
        List<String> avisos
) {
}
