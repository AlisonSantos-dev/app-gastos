package dev.alisonsantos.appgastos.seguranca;

import dev.alisonsantos.appgastos.comum.RegraNegocioException;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.usuario.Usuario;
import dev.alisonsantos.appgastos.usuario.UsuarioRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quem está fazendo a requisição.
 *
 * REGRA DE OURO DA ÁREA DO MEMBRO: a pessoa vem SEMPRE daqui, do token
 * conferido pelo Spring Security, e NUNCA de um parâmetro da URL. Assim,
 * não adianta a Gabriella trocar um id na URL para ver os dados da Marlene:
 * não existe id nenhum para trocar.
 *
 * E o usuário é lido do banco a cada requisição: se ele for desativado,
 * perde o acesso na hora, mesmo com um token que ainda não venceu.
 */
@Component
public class UsuarioAtual {

    private final UsuarioRepository usuarioRepository;

    public UsuarioAtual(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    /** O usuário logado (ativo), lido do banco. */
    @Transactional(readOnly = true)
    public Usuario usuario() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (!(autenticacao instanceof JwtAuthenticationToken token)) {
            throw new CredenciaisInvalidasException();
        }
        Long id = Long.valueOf(token.getToken().getSubject());
        Usuario usuario = usuarioRepository.findWithPessoaById(id)
                .orElseThrow(CredenciaisInvalidasException::new);
        if (!usuario.isAtivo()) {
            throw new CredenciaisInvalidasException();
        }
        return usuario;
    }

    /** A pessoa que o usuário logado representa. */
    @Transactional(readOnly = true)
    public Pessoa pessoa() {
        Pessoa pessoa = usuario().getPessoa();
        if (pessoa == null) {
            throw new RegraNegocioException("O seu usuário não está ligado a nenhuma pessoa. Peça ao administrador para ligar.");
        }
        return pessoa;
    }
}
