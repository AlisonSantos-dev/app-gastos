package dev.alisonsantos.appgastos.usuario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Criar um usuário (só o administrador).
 *
 * Exemplo, o login da Gabriella:
 *   { "email": "gabriella@exemplo.com", "senha": "senhaInicial123",
 *     "perfil": "MEMBRO", "pessoaId": 2 }
 *
 * A senha inicial é combinada com a pessoa, e ela troca no primeiro acesso.
 */
public record UsuarioRequest(

        @NotBlank(message = "é obrigatório")
        @Email(message = "deve ser um e-mail válido")
        @Size(max = 150, message = "deve ter no máximo 150 caracteres")
        String email,

        @NotBlank(message = "é obrigatória")
        String senha,

        @NotNull(message = "é obrigatório (ADMIN ou MEMBRO)")
        Perfil perfil,

        Long pessoaId
) {

    /** Esconde a senha caso o objeto seja impresso num log. */
    @Override
    public String toString() {
        return "UsuarioRequest[email=" + email + ", senha=***, perfil=" + perfil + ", pessoaId=" + pessoaId + "]";
    }
}
