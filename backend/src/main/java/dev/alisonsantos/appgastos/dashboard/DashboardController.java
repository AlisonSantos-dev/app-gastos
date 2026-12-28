package dev.alisonsantos.appgastos.dashboard;

import dev.alisonsantos.appgastos.acesso.Autorizacao;
import org.springframework.security.access.prepost.PreAuthorize;
import dev.alisonsantos.appgastos.comum.Competencia;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * O dashboard.
 *
 * GET /api/dashboard/2027-01              o admin: todo mundo, ao vivo
 * GET /api/dashboard/2027-01?pessoaId=3   o admin: só a parte de uma pessoa
 * GET /api/eu/dashboard/2026-12           o membro: só a parte dele, dos meses publicados
 *
 * O /api/** é só do ADMIN e o /api/eu/** é de qualquer usuário logado
 * (ver SegurancaConfig). Na rota do membro não existe pessoaId: quem é a
 * pessoa, o app descobre pelo token.
 */
@RestController
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @PreAuthorize(Autorizacao.DASHBOARD_FAMILIA)
    @GetMapping("/api/dashboard/{competencia}")
    public DashboardResponse doAdmin(@PathVariable String competencia,
                                     @RequestParam(required = false) Long pessoaId) {
        return service.doAdmin(Competencia.ler(competencia), pessoaId);
    }

    @PreAuthorize(Autorizacao.DASHBOARD_PROPRIO)
    @GetMapping("/api/eu/dashboard/{competencia}")
    public DashboardResponse doMembro(@PathVariable String competencia) {
        return service.doMembro(Competencia.ler(competencia));
    }
}
