package dev.alisonsantos.appgastos.contestacao;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * "Não é minha": o membro contesta uma compra do mês publicado dele.
 * O transacaoId vem da linha do detalhe do mês (GET /api/eu/meses/{mes}).
 *
 * Exemplo: { "transacaoId": 1234, "motivo": "Não reconheço essa compra" }
 */
public record ContestacaoRequest(

        @NotNull(message = "é obrigatório")
        Long transacaoId,

        @Size(max = 255, message = "deve ter no máximo 255 caracteres")
        String motivo
) {
}
