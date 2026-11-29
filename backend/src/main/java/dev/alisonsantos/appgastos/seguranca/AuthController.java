package dev.alisonsantos.appgastos.seguranca;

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
import org.springframework.web.bind.annotation.RestController;

/**
 * Login e o próprio usuário.
 *
 * POST /api/auth/login    e-mail e senha → token (aberto a todos)
 * GET  /api/auth/eu       quem sou eu (qualquer usuário logado)
 * POST /api/auth/senha    troca a própria senha (qualquer usuário logado)
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UsuarioService usuarioService;
    private final TokenService tokenService;
    private final LimitadorTentativas limitador;

    public AuthController(UsuarioService usuarioService, TokenService tokenService, LimitadorTentativas limitador) {
        this.usuarioService = usuarioService;
        this.tokenService = tokenService;
        this.limitador = limitador;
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
}
