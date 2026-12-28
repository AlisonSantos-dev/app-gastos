package dev.alisonsantos.appgastos.contafixa;

import dev.alisonsantos.appgastos.acesso.Autorizacao;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Quem pode ver cada grupo de contas fixas (só o ADMIN).
 *
 * GET /api/contas-fixas/grupos                             os grupos e quem vê cada um
 * PUT /api/contas-fixas/grupos/{grupo}/visibilidade        define quem vê (ex.: grupo "Nossa casa")
 *
 * O nome do grupo vai na URL. Com espaço, o Postman já troca por %20
 * sozinho: /api/contas-fixas/grupos/Nossa%20casa/visibilidade
 */
@RestController
@RequestMapping("/api/contas-fixas/grupos")
public class GrupoVisibilidadeController {

    private final GrupoVisibilidadeService service;

    public GrupoVisibilidadeController(GrupoVisibilidadeService service) {
        this.service = service;
    }

    @PreAuthorize(Autorizacao.CADASTROS_VER)
    @GetMapping
    public List<GrupoResponse> listar() {
        return service.listar();
    }

    @PreAuthorize(Autorizacao.CADASTROS_EDITAR)
    @PutMapping("/{grupo}/visibilidade")
    public GrupoResponse definir(@PathVariable String grupo, @Valid @RequestBody VisibilidadeGrupoRequest pedido) {
        return service.definir(grupo, pedido.pessoaIds());
    }
}
