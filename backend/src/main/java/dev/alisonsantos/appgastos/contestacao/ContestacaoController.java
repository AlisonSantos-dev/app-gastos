package dev.alisonsantos.appgastos.contestacao;

import dev.alisonsantos.appgastos.acesso.Autorizacao;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * As contestações, do lado do administrador.
 *
 * GET  /api/contestacoes?status=ABERTA        as que esperam resposta (padrão: ABERTA)
 * POST /api/contestacoes/{id}/resolver        aceita ou recusa
 */
@RestController
@RequestMapping("/api/contestacoes")
public class ContestacaoController {

    private final ContestacaoService service;

    public ContestacaoController(ContestacaoService service) {
        this.service = service;
    }

    @PreAuthorize(Autorizacao.CONTESTACOES_VER)
    @GetMapping
    public List<ContestacaoResponse> listar(@RequestParam(defaultValue = "ABERTA") StatusContestacao status) {
        return service.listar(status);
    }

    @PreAuthorize(Autorizacao.CONTESTACOES_EDITAR)
    @PostMapping("/{id}/resolver")
    public ContestacaoResponse resolver(@PathVariable Long id, @Valid @RequestBody RespostaContestacaoRequest pedido) {
        return service.resolver(id, pedido.aceita(), pedido.resposta());
    }
}
