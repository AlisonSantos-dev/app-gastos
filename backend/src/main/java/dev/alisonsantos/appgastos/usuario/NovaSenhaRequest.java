package dev.alisonsantos.appgastos.usuario;

import jakarta.validation.constraints.NotBlank;

/**
 * Troca de senha.
 *
 * Pelo próprio usuário: senhaAtual + novaSenha (a atual confirma que é ele mesmo).
 * Pelo administrador, redefinindo a de alguém: só novaSenha.
 */
public record NovaSenhaRequest(

        String senhaAtual,

        @NotBlank(message = "é obrigatória")
        String novaSenha
) {

    @Override
    public String toString() {
        return "NovaSenhaRequest[***]";
    }
}
