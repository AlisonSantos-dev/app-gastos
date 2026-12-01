package dev.alisonsantos.appgastos.contafixa;

import dev.alisonsantos.appgastos.comum.RecursoNaoEncontradoException;
import dev.alisonsantos.appgastos.comum.RegraNegocioException;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.PessoaService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Quem pode ver cada grupo de contas fixas (só o administrador configura).
 */
@Service
public class GrupoVisibilidadeService {

    private final ContaFixaRepository contaFixaRepository;
    private final GrupoVisivelRepository repository;
    private final PessoaService pessoaService;

    public GrupoVisibilidadeService(ContaFixaRepository contaFixaRepository, GrupoVisivelRepository repository,
                                    PessoaService pessoaService) {
        this.contaFixaRepository = contaFixaRepository;
        this.repository = repository;
        this.pessoaService = pessoaService;
    }

    /** Os grupos que existem nas contas fixas, com quem pode ver cada um. */
    @Transactional(readOnly = true)
    public List<GrupoResponse> listar() {
        Map<String, List<GrupoVisivel>> visibilidade = repository.findAllByOrderByGrupoAsc().stream()
                .collect(Collectors.groupingBy(g -> VisibilidadeContas.normalizar(g.getGrupo())));

        Map<String, Long> contasPorGrupo = contaFixaRepository.findAll().stream()
                .filter(c -> c.isAtiva() && c.getGrupo() != null)
                .collect(Collectors.groupingBy(ContaFixa::getGrupo, Collectors.counting()));

        return contasPorGrupo.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> resposta(e.getKey(), e.getValue(),
                        visibilidade.getOrDefault(VisibilidadeContas.normalizar(e.getKey()), List.of())))
                .toList();
    }

    /** Define quem pode ver o grupo (substitui a lista anterior). */
    @Transactional
    public GrupoResponse definir(String grupoPedido, List<Long> pessoaIds) {
        // O nome "oficial" do grupo é o que está nas contas fixas
        String grupo = contaFixaRepository.findAll().stream()
                .map(ContaFixa::getGrupo)
                .filter(Objects::nonNull)
                .filter(g -> VisibilidadeContas.normalizar(g).equals(VisibilidadeContas.normalizar(grupoPedido)))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Nenhuma conta fixa usa o grupo \"" + grupoPedido + "\"."));

        List<Pessoa> pessoas = new LinkedHashSet<>(pessoaIds).stream()
                .map(id -> {
                    Pessoa pessoa = pessoaService.encontrar(id);
                    if (!pessoa.isAtivo()) {
                        throw new RegraNegocioException("A pessoa \"" + pessoa.getNome() + "\" está desativada.");
                    }
                    return pessoa;
                })
                .toList();

        repository.deleteByGrupo(grupo);
        repository.flush();
        List<GrupoVisivel> novas = pessoas.stream().map(p -> new GrupoVisivel(grupo, p)).toList();
        repository.saveAll(novas);

        long contas = contaFixaRepository.findAll().stream()
                .filter(c -> c.isAtiva() && grupo.equals(c.getGrupo()))
                .count();
        return resposta(grupo, contas, novas);
    }

    private GrupoResponse resposta(String grupo, long contas, List<GrupoVisivel> visiveis) {
        return new GrupoResponse(grupo, contas, visiveis.stream()
                .map(v -> new GrupoResponse.PessoaQueVe(v.getPessoa().getId(), v.getPessoa().getNome()))
                .sorted(Comparator.comparing(GrupoResponse.PessoaQueVe::pessoa))
                .toList());
    }
}
