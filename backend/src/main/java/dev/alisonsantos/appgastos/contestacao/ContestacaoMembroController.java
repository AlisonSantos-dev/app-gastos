package dev.alisonsantos.appgastos.contestacao;

import dev.alisonsantos.appgastos.acesso.Autorizacao;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * "Não é minha", do lado do membro.
 *
 * GET  /api/eu/contestacoes     as contestações dele, com a resposta do admin
 * POST /api/eu/contestacoes     contesta uma compra (201)
 */
@RestController
@RequestMapping("/api/eu/contestacoes")
public class ContestacaoMembroController {

    private final ContestacaoService service;

    public ContestacaoMembroController(ContestacaoService service) {
        this.service = service;
    }

    @PreAuthorize(Autorizacao.MEUS_MESES_VER)
    @GetMapping
    public List<ContestacaoResponse> minhas() {
        return service.minhas();
    }

    @PreAuthorize(Autorizacao.MEUS_MESES_EDITAR)
    @PostMapping
    public ResponseEntity<ContestacaoResponse> contestar(@Valid @RequestBody ContestacaoRequest pedido) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.contestar(pedido));
    }
}
