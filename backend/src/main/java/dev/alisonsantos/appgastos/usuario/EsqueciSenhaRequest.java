package dev.alisonsantos.appgastos.usuario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** POST /api/auth/esqueci-senha */
public record EsqueciSenhaRequest(
        @NotBlank(message = "é obrigatório")
        @Email(message = "deve ser um e-mail válido")
        String email
) {
}
