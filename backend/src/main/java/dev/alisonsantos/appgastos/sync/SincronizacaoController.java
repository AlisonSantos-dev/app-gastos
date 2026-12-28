package dev.alisonsantos.appgastos.sync;

import dev.alisonsantos.appgastos.acesso.Autorizacao;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Sincronização com a Pluggy.
 *
 * POST /api/sync          sincroniza agora (o botão "Sincronizar agora")
 * GET  /api/sync/ultima   a última sincronização (manual ou automática),
 *                         os avisos das conexões e quando roda a próxima
 *
 * O POST é POST (e não GET) porque altera dados: cria e atualiza registros.
 * O sync também roda sozinho (SincronizacaoAgendada); este endpoint fica
 * para quando você quiser forçar uma atualização na hora.
 */
@RestController
@RequestMapping("/api/sync")
public class SincronizacaoController {

    private final SincronizacaoService sincronizacaoService;

    public SincronizacaoController(SincronizacaoService sincronizacaoService) {
        this.sincronizacaoService = sincronizacaoService;
    }

    @PreAuthorize(Autorizacao.CADASTROS_EDITAR)
    @PostMapping
    public ResponseEntity<?> sincronizar() {
        try {
            return ResponseEntity.ok(sincronizacaoService.sincronizar());
        } catch (IllegalStateException e) {
            // 409 Conflict: já tem uma sincronização rodando
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("mensagem", e.getMessage()));
        }
    }

    @PreAuthorize(Autorizacao.CADASTROS_VER)
    @GetMapping("/ultima")
    public UltimaSincronizacaoResponse ultima() {
        return sincronizacaoService.ultima();
    }
}
