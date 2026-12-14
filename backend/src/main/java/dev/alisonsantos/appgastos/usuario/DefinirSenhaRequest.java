package dev.alisonsantos.appgastos.usuario;

import jakarta.validation.constraints.NotBlank;

/** POST /api/auth/definir-senha : o código do link e a senha nova. */
public record DefinirSenhaRequest(
        @NotBlank(message = "é obrigatório")
        String codigo,

        @NotBlank(message = "é obrigatória")
        String novaSenha
) {

    /** Esconde a senha e o código caso o objeto seja impresso num log. */
    @Override
    public String toString() {
        return "DefinirSenhaRequest[***]";
    }
}
