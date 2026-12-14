package dev.alisonsantos.appgastos.seguranca;

import dev.alisonsantos.appgastos.usuario.AcessoPorEmailService;
import dev.alisonsantos.appgastos.usuario.DefinirSenhaRequest;
import dev.alisonsantos.appgastos.usuario.EsqueciSenhaRequest;
import dev.alisonsantos.appgastos.usuario.LinkSenhaService;
import dev.alisonsantos.appgastos.usuario.NovaSenhaRequest;
import dev.alisonsantos.appgastos.usuario.Usuario;
import dev.alisonsantos.appgastos.usuario.UsuarioResponse;
import dev.alisonsantos.appgastos.usuario.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Login e o próprio usuário.
 *
 * POST /api/auth/login    e-mail e senha → token (aberto a todos)
 * GET  /api/auth/eu       quem sou eu (qualquer usuário logado)
 * POST /api/auth/senha    troca a própria senha (qualquer usuário logado)
 *
 * Sem login (Etapa 29):
 * POST /api/auth/esqueci-senha    manda o e-mail com o link (resposta sempre 204)
 * GET  /api/auth/link-senha       confere o link do e-mail (?codigo=...)
 * POST /api/auth/definir-senha    cria a senha nova com o link
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UsuarioService usuarioService;
    private final TokenService tokenService;
    private final LimitadorTentativas limitador;
    private final AcessoPorEmailService acessoPorEmail;
    private final LinkSenhaService linkSenhaService;

    public AuthController(UsuarioService usuarioService, TokenService tokenService, LimitadorTentativas limitador,
                          AcessoPorEmailService acessoPorEmail, LinkSenhaService linkSenhaService) {
        this.usuarioService = usuarioService;
        this.tokenService = tokenService;
        this.limitador = limitador;
        this.acessoPorEmail = acessoPorEmail;
        this.linkSenhaService = linkSenhaService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest pedido) {
        limitador.verificar(pedido.email());

        Usuario usuario;
        try {
            usuario = usuarioService.autenticar(pedido.email(), pedido.senha());
        } catch (CredenciaisInvalidasException e) {
            limitador.registrarFalha(pedido.email());
            throw e;
        }
        limitador.limpar(pedido.email());

        TokenService.TokenGerado token = tokenService.gerar(usuario);
        return new LoginResponse(token.token(), "Bearer", token.expiraEm(), UsuarioResponse.de(usuario));
    }

    @GetMapping("/eu")
    public UsuarioResponse eu(@AuthenticationPrincipal Jwt token) {
        return usuarioService.resposta(Long.valueOf(token.getSubject()));
    }

    @PostMapping("/senha")
    public ResponseEntity<Void> trocarSenha(@AuthenticationPrincipal Jwt token,
                                            @Valid @RequestBody NovaSenhaRequest pedido) {
        usuarioService.trocarPropriaSenha(Long.valueOf(token.getSubject()), pedido.senhaAtual(), pedido.novaSenha());
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------
    // Sem login: "esqueci minha senha" e o link do e-mail
    // ------------------------------------------------------------------

    /**
     * Sempre 204, exista o e-mail ou não. Se a resposta mudasse, qualquer
     * pessoa descobriria quais e-mails têm login no app.
     */
    @PostMapping("/esqueci-senha")
    public ResponseEntity<Void> esqueciSenha(@Valid @RequestBody EsqueciSenhaRequest pedido) {
        acessoPorEmail.esqueciSenha(pedido.email());
        return ResponseEntity.noContent().build();
    }

    /** A tela "Criar senha" confere o link antes de mostrar o formulário. */
    @GetMapping("/link-senha")
    public LinkSenhaService.InfoLink linkSenha(@RequestParam String codigo) {
        return linkSenhaService.consultar(codigo);
    }

    @PostMapping("/definir-senha")
    public ResponseEntity<Void> definirSenha(@Valid @RequestBody DefinirSenhaRequest pedido) {
        String email = linkSenhaService.definirSenha(pedido.codigo(), pedido.novaSenha());
        // Se o login estava bloqueado por senhas erradas, a senha nova libera
        limitador.limpar(email);
        return ResponseEntity.noContent().build();
    }
}
