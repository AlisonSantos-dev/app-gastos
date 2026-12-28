package dev.alisonsantos.appgastos.usuario;

import dev.alisonsantos.appgastos.acesso.Autorizacao;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Cadastro de usuários. Só o ADMIN acessa (ver SegurancaConfig).
 *
 * GET    /api/usuarios
 * POST   /api/usuarios                       (201)
 * DELETE /api/usuarios/{id}                  desativa (204)
 * POST   /api/usuarios/{id}/reativar         (204)
 * POST   /api/usuarios/{id}/senha            redefine a senha de alguém (204)
 * POST   /api/usuarios/{id}/convite          manda o e-mail para a pessoa criar a senha
 * PUT    /api/usuarios/{id}/email            troca o e-mail (o login) de alguém
 * PUT    /api/usuarios/{id}/perfil           troca o perfil de acesso de alguém
 */
@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService service;
    private final AcessoPorEmailService acessoPorEmail;

    public UsuarioController(UsuarioService service, AcessoPorEmailService acessoPorEmail) {
        this.service = service;
        this.acessoPorEmail = acessoPorEmail;
    }

    @PreAuthorize(Autorizacao.ACESSO)
    @GetMapping
    public List<UsuarioResponse> listar() {
        return service.listar();
    }

    @PreAuthorize(Autorizacao.ACESSO)
    @PostMapping
    public ResponseEntity<UsuarioResponse> criar(@Valid @RequestBody UsuarioRequest pedido) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.criar(pedido));
    }

    /**
     * @AuthenticationPrincipal Jwt: o token de quem fez a chamada, já
     * conferido pelo Spring Security. O "subject" dele é o id do usuário.
     */
    @PreAuthorize(Autorizacao.ACESSO)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desativar(@PathVariable Long id, @AuthenticationPrincipal Jwt token) {
        service.desativar(id, Long.valueOf(token.getSubject()));
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize(Autorizacao.ACESSO)
    @PostMapping("/{id}/reativar")
    public ResponseEntity<Void> reativar(@PathVariable Long id) {
        service.reativar(id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize(Autorizacao.ACESSO)
    @PostMapping("/{id}/senha")
    public ResponseEntity<Void> redefinirSenha(@PathVariable Long id, @Valid @RequestBody NovaSenhaRequest pedido) {
        service.redefinirSenha(id, pedido.novaSenha());
        return ResponseEntity.noContent().build();
    }

    /**
     * Manda o convite por e-mail (primeiro acesso, ou para alguém que
     * esqueceu a senha). O link também volta na resposta.
     */
    @PreAuthorize(Autorizacao.ACESSO)
    @PostMapping("/{id}/convite")
    public ConviteResponse convidar(@PathVariable Long id) {
        return acessoPorEmail.convidar(id);
    }

    @PreAuthorize(Autorizacao.ACESSO)
    @PutMapping("/{id}/email")
    public UsuarioResponse alterarEmail(@PathVariable Long id, @Valid @RequestBody NovoEmailRequest pedido) {
        return service.alterarEmail(id, pedido.email());
    }

    @PreAuthorize(Autorizacao.ACESSO)
    @PutMapping("/{id}/perfil")
    public UsuarioResponse alterarPerfil(@PathVariable Long id, @Valid @RequestBody TrocarPerfilRequest pedido,
                                         @AuthenticationPrincipal Jwt token) {
        return service.alterarPerfil(id, pedido.perfilId(), Long.valueOf(token.getSubject()));
    }
}
