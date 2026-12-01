package dev.alisonsantos.appgastos.contafixa;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Quem pode ver o grupo. A lista SUBSTITUI a anterior (lista vazia = ninguém além de quem paga).
 *
 * Exemplo: { "pessoaIds": [2] }   → a Gabriella vê o grupo
 */
public record VisibilidadeGrupoRequest(

        @NotNull(message = "é obrigatório (pode ser uma lista vazia)")
        List<Long> pessoaIds
) {
}
