package dev.alisonsantos.appgastos.contestacao;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A resposta do administrador.
 *
 * Exemplo: { "aceita": true, "resposta": "Era da Marlene, já corrigi" }
 */
public record RespostaContestacaoRequest(

        @NotNull(message = "é obrigatório (true = não era dela; false = era dela mesmo)")
        Boolean aceita,

        @Size(max = 255, message = "deve ter no máximo 255 caracteres")
        String resposta
) {
}
