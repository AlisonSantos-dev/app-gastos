package dev.alisonsantos.appgastos.acesso;

import dev.alisonsantos.appgastos.comum.RegraNegocioException;
import dev.alisonsantos.appgastos.usuario.Usuario;
import dev.alisonsantos.appgastos.usuario.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

/**
 * A trava que impede o app de ficar sem ninguém que administre o acesso.
 *
 * Usada em TODA mudança que mexe em acesso (editar perfil, excluir perfil, trocar o
 * perfil de um usuário, desativar usuário). O fluxo é sempre o mesmo:
 *   1. travar()      trava os perfis (duas mudanças ao mesmo tempo esperam uma à outra)
 *   2. aplicar a mudança
 *   3. verificar()   confere o resultado; se a regra quebrou, lança erro e a transação
 *                    inteira volta atrás (nada é gravado)
 *
 * Duas regras:
 *   - depois da mudança, precisa sobrar ao menos um usuário ATIVO com ACESSO_ADMINISTRAR;
 *   - quem fez a mudança não pode ter tirado o PRÓPRIO acesso de administração.
 */
@Component
public class GuardaAcessoAdministrativo {

    private final PerfilAcessoRepository perfilRepository;
    private final UsuarioRepository usuarioRepository;
    private final EntityManager entityManager;

    public GuardaAcessoAdministrativo(PerfilAcessoRepository perfilRepository, UsuarioRepository usuarioRepository,
                                      EntityManager entityManager) {
        this.perfilRepository = perfilRepository;
        this.usuarioRepository = usuarioRepository;
        this.entityManager = entityManager;
    }

    public void travar() {
        perfilRepository.travarTodos();
    }

    /** @param atorId o usuário que está fazendo a mudança (vem do token) */
    public void verificar(Long atorId) {
        // Grava a mudança no banco (ainda dentro da transação) para as consultas abaixo a enxergarem
        entityManager.flush();

        if (atorId != null) {
            Usuario ator = usuarioRepository.findWithPessoaById(atorId).orElse(null);
            if (ator != null && (!ator.isAtivo() || !ator.getPerfil().tem(Permissao.ACESSO_ADMINISTRAR))) {
                throw new RegraNegocioException("Você não pode tirar o seu próprio acesso de administração.");
            }
        }
        if (usuarioRepository.contarAtivosComPermissao(Permissao.ACESSO_ADMINISTRAR) == 0) {
            throw new RegraNegocioException(
                    "O app não pode ficar sem administrador: precisa sobrar ao menos um usuário ativo com a permissão "
                            + "de administrar o acesso.");
        }
    }
}
