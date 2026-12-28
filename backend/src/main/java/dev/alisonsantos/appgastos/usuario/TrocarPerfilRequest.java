package dev.alisonsantos.appgastos.usuario;

import jakarta.validation.constraints.NotNull;

/** Trocar o perfil de acesso de um usuário (cada usuário tem exatamente um). */
public record TrocarPerfilRequest(

        @NotNull(message = "é obrigatório")
        Long perfilId
) {
}
