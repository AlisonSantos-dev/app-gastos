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
 * A senha é OPCIONAL (Etapa 29): sem senha, o login é criado travado
 * (com uma senha aleatória que ninguém conhece), e você manda o convite
 * por e-mail para a pessoa criar a dela.
 */
public record UsuarioRequest(

        @NotBlank(message = "é obrigatório")
        @Email(message = "deve ser um e-mail válido")
        @Size(max = 150, message = "deve ter no máximo 150 caracteres")
        String email,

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
