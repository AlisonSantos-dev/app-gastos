package dev.alisonsantos.appgastos.acesso;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * A gestão de perfis de acesso (só quem tem ACESSO_ADMINISTRAR).
 *
 * GET    /api/permissoes     o catálogo de permissões, agrupado por tela
 * GET    /api/perfis         a tabela: nome, quantidade de permissões e de usuários
 * GET    /api/perfis/{id}    um perfil com a lista de permissões
 * POST   /api/perfis         cria (nome + permissões)
 * PUT    /api/perfis/{id}    altera (nome + lista completa de permissões)
 * DELETE /api/perfis/{id}    exclui (422 se houver usuários com o perfil)
 */
@RestController
@RequestMapping("/api")
public class PerfilAcessoController {

    private final PerfilAcessoService service;

    public PerfilAcessoController(PerfilAcessoService service) {
        this.service = service;
    }

    @PreAuthorize(Autorizacao.ACESSO)
    @GetMapping("/permissoes")
    public List<TelaPermissoesResponse> permissoes() {
        return TelaPermissoesResponse.catalogo();
    }

    @PreAuthorize(Autorizacao.ACESSO)
    @GetMapping("/perfis")
    public List<PerfilResumoResponse> listar() {
        return service.listar();
    }

    @PreAuthorize(Autorizacao.ACESSO)
    @GetMapping("/perfis/{id}")
    public PerfilResponse obter(@PathVariable Long id) {
        return service.obter(id);
    }

    @PreAuthorize(Autorizacao.ACESSO)
    @PostMapping("/perfis")
    public ResponseEntity<PerfilResponse> criar(@Valid @RequestBody PerfilRequest pedido) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.criar(pedido));
    }

    @PreAuthorize(Autorizacao.ACESSO)
    @PutMapping("/perfis/{id}")
    public PerfilResponse atualizar(@PathVariable Long id, @Valid @RequestBody PerfilRequest pedido,
                                    @AuthenticationPrincipal Jwt token) {
        return service.atualizar(id, pedido, Long.valueOf(token.getSubject()));
    }

    @PreAuthorize(Autorizacao.ACESSO)
    @DeleteMapping("/perfis/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id, @AuthenticationPrincipal Jwt token) {
        service.excluir(id, Long.valueOf(token.getSubject()));
        return ResponseEntity.noContent().build();
    }
}
