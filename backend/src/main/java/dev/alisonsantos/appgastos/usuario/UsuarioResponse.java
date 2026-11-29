package dev.alisonsantos.appgastos.usuario;

import java.time.Instant;

/** Um usuário como a API devolve (sem a senha, claro). */
public record UsuarioResponse(
        Long id,
        String email,
        String perfil,
        Long pessoaId,
        String pessoa,
        boolean ativo,
        Instant ultimoAcesso
) {

    public static UsuarioResponse de(Usuario u) {
        return new UsuarioResponse(
                u.getId(),
                u.getEmail(),
                u.getPerfil().name(),
                u.getPessoa() == null ? null : u.getPessoa().getId(),
                u.getPessoa() == null ? null : u.getPessoa().getNome(),
                u.isAtivo(),
                u.getUltimoAcesso());
    }
}
