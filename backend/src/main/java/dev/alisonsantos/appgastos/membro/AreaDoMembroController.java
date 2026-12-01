package dev.alisonsantos.appgastos.membro;

import dev.alisonsantos.appgastos.comum.Competencia;
import dev.alisonsantos.appgastos.contafixa.ContaFixaMesResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * A área do membro: o que a pessoa logada pode ver.
 *
 * GET /api/eu/meses                         os meses publicados, com o saldo de cada um
 * GET /api/eu/meses/2026-11                 o detalhe do mês: as linhas e os pagamentos
 * GET /api/eu/contas-fixas/2026-11          as contas fixas que ela pode ver no mês
 *
 * Repara que nenhuma rota recebe o id de uma pessoa: quem é a pessoa,
 * o app descobre pelo token. Não tem como pedir os dados de outra.
 */
@RestController
@RequestMapping("/api/eu")
public class AreaDoMembroController {

    private final AreaDoMembroService service;

    public AreaDoMembroController(AreaDoMembroService service) {
        this.service = service;
    }

    @GetMapping("/meses")
    public List<MesDoMembroResponse> meses() {
        return service.meses();
    }

    @GetMapping("/meses/{competencia}")
    public DetalheMesMembroResponse mes(@PathVariable String competencia) {
        return service.mes(Competencia.ler(competencia));
    }

    @GetMapping("/contas-fixas/{competencia}")
    public List<ContaFixaMesResponse> contasFixas(@PathVariable String competencia) {
        return service.contasFixas(Competencia.ler(competencia));
    }
}
