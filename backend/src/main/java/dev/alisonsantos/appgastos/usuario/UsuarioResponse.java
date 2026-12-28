package dev.alisonsantos.appgastos.usuario;

import dev.alisonsantos.appgastos.acesso.Permissao;

import java.time.Instant;
import java.util.List;

/**
 * Um usuário como a API devolve (sem a senha, claro).
 *
 * @param perfil     campo LEGADO ("ADMIN" ou "MEMBRO", derivado das permissões): fica só para
 *                   o app instalado no celular (PWA em cache) não quebrar logo depois do deploy.
 *                   Quem decide acesso são as permissões, não este campo.
 * @param permissoes tudo o que o perfil do usuário permite (nomes do enum Permissao)
 */
public record UsuarioResponse(
        Long id,
        String email,
        String perfil,
        Long perfilId,
        String perfilNome,
        Long pessoaId,
        String pessoa,
        boolean ativo,
        Instant ultimoAcesso,
        List<String> permissoes
) {

    public static UsuarioResponse de(Usuario u) {
        boolean administra = u.getPerfil().tem(Permissao.ACESSO_ADMINISTRAR);
        return new UsuarioResponse(
                u.getId(),
                u.getEmail(),
                administra ? "ADMIN" : "MEMBRO",
                u.getPerfil().getId(),
                u.getPerfil().getNome(),
                u.getPessoa() == null ? null : u.getPessoa().getId(),
                u.getPessoa() == null ? null : u.getPessoa().getNome(),
                u.isAtivo(),
                u.getUltimoAcesso(),
                u.getPerfil().getPermissoes().stream().map(Permissao::name).sorted().toList());
    }
}
