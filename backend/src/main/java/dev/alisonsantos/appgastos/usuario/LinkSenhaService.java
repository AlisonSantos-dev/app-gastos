package dev.alisonsantos.appgastos.usuario;

import dev.alisonsantos.appgastos.comum.RecursoNaoEncontradoException;
import dev.alisonsantos.appgastos.comum.RegraNegocioException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

/**
 * Cria e usa os links de senha (convite e "esqueci minha senha").
 *
 * Aqui fica só a parte do BANCO, dentro de transações. O envio do e-mail
 * fica no AcessoPorEmailService, FORA da transação: mandar um e-mail
 * pode levar alguns segundos, e o banco não deve ficar esperando.
 */
@Service
public class LinkSenhaService {

    /** O mesmo erro para link que não existe, venceu ou já foi usado: não dá pistas. */
    static final String LINK_INVALIDO =
            "Este link não vale mais: ele venceu ou já foi usado. Peça um novo.";

    private final LinkSenhaRepository repository;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final String frontUrl;

    public LinkSenhaService(LinkSenhaRepository repository,
                            UsuarioRepository usuarioRepository,
                            PasswordEncoder passwordEncoder,
                            @Value("${app.front-url:http://localhost:4200}") String frontUrl) {
        this.repository = repository;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        // Sem a barra do fim: "https://app.com/" vira "https://app.com"
        this.frontUrl = frontUrl.endsWith("/") ? frontUrl.substring(0, frontUrl.length() - 1) : frontUrl;
    }

    /** Um link pronto para ir no e-mail. */
    public record LinkGerado(String email, String nome, TipoLinkSenha tipo, String link, Instant expiraEm) {
    }

    /** O que a tela "Criar senha" mostra antes de a pessoa digitar (sem nada secreto). */
    public record InfoLink(String email, String nome, TipoLinkSenha tipo, Instant expiraEm) {
    }

    /** Convite (ou redefinição) para um usuário, a pedido do administrador. */
    @Transactional
    public LinkGerado gerar(Long usuarioId, TipoLinkSenha tipo) {
        Usuario usuario = usuarioRepository.findWithPessoaById(usuarioId)
                .orElseThrow(() -> RecursoNaoEncontradoException.de("Usuário", usuarioId));
        if (!usuario.isAtivo()) {
            throw new RegraNegocioException("Este login está desativado. Reative antes de enviar o convite.");
        }
        return gerarPara(usuario, tipo);
    }

    /**
     * "Esqueci minha senha". Vazio quando o e-mail não existe (ou o login
     * está desativado): quem chama NÃO conta isso para a tela.
     */
    @Transactional
    public Optional<LinkGerado> gerarRedefinicao(String email) {
        return usuarioRepository.findByEmail(Usuario.normalizarEmail(email))
                .filter(Usuario::isAtivo)
                .map(usuario -> gerarPara(usuario, TipoLinkSenha.REDEFINICAO));
    }

    @Transactional(readOnly = true)
    public InfoLink consultar(String codigo) {
        LinkSenha link = validoOuErro(codigo);
        Usuario usuario = link.getUsuario();
        return new InfoLink(usuario.getEmail(), nome(usuario), link.getTipo(), link.getExpiraEm());
    }

    /**
     * Cria a senha nova com o link. O link é "queimado" (vale uma vez só),
     * e os outros links pendentes da pessoa deixam de valer.
     *
     * @return o e-mail do usuário (para liberar o login, se estava bloqueado)
     */
    @Transactional
    public String definirSenha(String codigo, String novaSenha) {
        LinkSenha link = validoOuErro(codigo);
        SenhaForte.validar(novaSenha);

        Usuario usuario = link.getUsuario();
        usuario.trocarSenha(passwordEncoder.encode(novaSenha));
        link.marcarUsado(Instant.now());

        // Grava o "usado" antes de apagar os outros (o DELETE só apaga os NÃO usados)
        repository.flush();
        repository.apagarNaoUsados(usuario.getId());
        return usuario.getEmail();
    }

    // ------------------------------------------------------------------

    private LinkGerado gerarPara(Usuario usuario, TipoLinkSenha tipo) {
        // Um link novo cancela os anteriores: só o último e-mail vale
        repository.apagarNaoUsados(usuario.getId());

        String codigo = CodigoSeguro.gerar();
        LinkSenha link = repository.save(new LinkSenha(usuario, tipo, CodigoSeguro.hash(codigo), Instant.now()));
        return new LinkGerado(usuario.getEmail(), nome(usuario), tipo,
                frontUrl + "/definir-senha?codigo=" + codigo, link.getExpiraEm());
    }

    private LinkSenha validoOuErro(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            throw new RegraNegocioException(LINK_INVALIDO);
        }
        Instant agora = Instant.now();
        return repository.findByCodigoHash(CodigoSeguro.hash(codigo.trim()))
                .filter(link -> link.valido(agora) && link.getUsuario().isAtivo())
                .orElseThrow(() -> new RegraNegocioException(LINK_INVALIDO));
    }

    private static String nome(Usuario usuario) {
        return usuario.getPessoa() != null ? usuario.getPessoa().getNome() : usuario.getEmail();
    }
}
