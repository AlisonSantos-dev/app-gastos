package dev.alisonsantos.appgastos.seguranca;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(

        @NotBlank(message = "é obrigatório")
        String email,

        @NotBlank(message = "é obrigatória")
        String senha
) {

    /** Nunca imprimir a senha num log. */
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + ", senha=***]";
    }
}
