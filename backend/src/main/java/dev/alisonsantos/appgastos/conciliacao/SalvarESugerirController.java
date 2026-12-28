package dev.alisonsantos.appgastos.conciliacao;

import dev.alisonsantos.appgastos.acesso.Autorizacao;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * POST /api/transacoes/{id}/salvar      o salvar único do editor (nome + categoria + destino + confirmar)
 * GET  /api/transacoes/{id}/sugestoes   os atalhos "já usados antes"
 */
@RestController
@RequestMapping("/api/transacoes/{id}")
public class SalvarESugerirController {

    private final SalvarTransacaoService salvarService;
    private final SugestaoNomeService sugestaoService;

    public SalvarESugerirController(SalvarTransacaoService salvarService, SugestaoNomeService sugestaoService) {
        this.salvarService = salvarService;
        this.sugestaoService = sugestaoService;
    }

    @PreAuthorize(Autorizacao.EDITAR_TRANSACOES)
    @PostMapping("/salvar")
    public SalvarTransacaoResponse salvar(@PathVariable Long id, @Valid @RequestBody SalvarTransacaoRequest pedido) {
        return salvarService.salvar(id, pedido);
    }

    @PreAuthorize(Autorizacao.EDITAR_TRANSACOES)
    @GetMapping("/sugestoes")
    public List<SugestaoNomeResponse> sugestoes(@PathVariable Long id) {
        return sugestaoService.sugerir(id);
    }
}
