package dev.alisonsantos.appgastos.contestacao;

import dev.alisonsantos.appgastos.escopo.EscopoPessoa;
import dev.alisonsantos.appgastos.comum.RecursoNaoEncontradoException;
import dev.alisonsantos.appgastos.comum.RegraNegocioException;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.seguranca.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.List;

/**
 * O botão "Não é minha".
 *
 * Segurança: o membro só consegue contestar uma compra que ESTÁ nas linhas
 * publicadas DELE. Se ele mandar o id de uma compra de outra pessoa, a
 * resposta é a mesma de uma compra que não existe (404), sem revelar nada.
 */
@Service
public class ContestacaoService {

    private final ContestacaoRepository repository;
    private final UsuarioAtual usuarioAtual;
    private final EscopoPessoa escopo;

    public ContestacaoService(ContestacaoRepository repository, UsuarioAtual usuarioAtual, EscopoPessoa escopo) {
        this.repository = repository;
        this.usuarioAtual = usuarioAtual;
        this.escopo = escopo;
    }

    // ------------------------------------------------------------------
    // O membro
    // ------------------------------------------------------------------

    @Transactional
    public ContestacaoResponse contestar(ContestacaoRequest pedido) {
        Pessoa pessoa = usuarioAtual.pessoa();

        List<ContestacaoRepository.LinhaPublicada> linhas =
                repository.linhasPublicadas(pessoa.getId(), pedido.transacaoId());
        if (linhas.isEmpty()) {
            throw new RecursoNaoEncontradoException("Essa compra não está nos seus meses publicados.");
        }
        if (repository.existsByPessoaIdAndTransacaoIdAndStatus(pessoa.getId(), pedido.transacaoId(),
                StatusContestacao.ABERTA)) {
            throw new RegraNegocioException("Você já contestou essa compra. Aguarde a resposta.");
        }

        ContestacaoRepository.LinhaPublicada linha = linhas.getFirst();
        String motivo = pedido.motivo() == null || pedido.motivo().isBlank() ? null : pedido.motivo().trim();
        Contestacao contestacao = repository.save(new Contestacao(pessoa, YearMonth.from(linha.getCompetencia()),
                pedido.transacaoId(), linha.getDescricao(), linha.getValor(), motivo));
        return ContestacaoResponse.de(contestacao);
    }

    @Transactional(readOnly = true)
    public List<ContestacaoResponse> minhas() {
        Pessoa pessoa = usuarioAtual.pessoa();
        return repository.findByPessoaIdOrderByCriadoEmDesc(pessoa.getId()).stream()
                .map(ContestacaoResponse::de)
                .toList();
    }

    // ------------------------------------------------------------------
    // O administrador
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<ContestacaoResponse> listar(StatusContestacao status) {
        // Quem não vê a família toda só enxerga as contestações da própria pessoa
        Long restrita = escopo.pessoaRestrita();
        return repository.findByStatusOrderByCriadoEmAsc(status).stream()
                .filter(c -> restrita == null || restrita.equals(c.getPessoa().getId()))
                .map(ContestacaoResponse::de)
                .toList();
    }

    /**
     * Responde a contestação. Aceitar NÃO muda o mês publicado sozinho:
     * o admin corrige o dono da compra (PATCH /api/transacoes/{id}),
     * reabre o mês e publica de novo. Assim, a foto nunca muda sem você ver.
     */
    @Transactional
    public ContestacaoResponse resolver(Long id, boolean aceita, String resposta) {
        Contestacao contestacao = repository.findById(id)
                .orElseThrow(() -> RecursoNaoEncontradoException.de("Contestação", id));
        Long restrita = escopo.pessoaRestrita();
        if (restrita != null && !restrita.equals(contestacao.getPessoa().getId())) {
            throw RecursoNaoEncontradoException.de("Contestação", id);
        }
        contestacao.resolver(aceita, resposta == null || resposta.isBlank() ? null : resposta.trim());
        return ContestacaoResponse.de(contestacao);
    }
}
