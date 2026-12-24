package dev.alisonsantos.appgastos.conciliacao;

import dev.alisonsantos.appgastos.divisao.ModoDivisao;
import dev.alisonsantos.appgastos.divisao.ParteDivisaoRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Para quem vai a compra: UM dono ou uma divisão entre pessoas.
 *
 * Exemplos:
 *   { "tipo": "DONO", "pessoaId": 3 }
 *   { "tipo": "DIVISAO", "modo": "PERCENTUAL", "partes": [{"pessoaId": 1, "percentual": 60}, {"pessoaId": 2, "percentual": 40}] }
 *
 * Os campos que não pertencem ao tipo escolhido são ignorados.
 */
public record DestinoRequest(

        @NotNull(message = "é obrigatório (DONO ou DIVISAO)")
        Tipo tipo,

        Long pessoaId,

        ModoDivisao modo,

        List<@Valid ParteDivisaoRequest> partes
) {

    public enum Tipo {
        DONO,
        DIVISAO
    }
}
