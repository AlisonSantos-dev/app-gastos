package dev.alisonsantos.appgastos.acesso;

import java.util.List;

/** Um perfil com as permissões dele (para a tela de edição). */
public record PerfilResponse(Long id, String nome, List<String> permissoes, long qtdUsuarios) {

    public static PerfilResponse de(PerfilAcesso perfil, long qtdUsuarios) {
        return new PerfilResponse(perfil.getId(), perfil.getNome(),
                perfil.getPermissoes().stream().map(Permissao::name).sorted().toList(), qtdUsuarios);
    }
}
