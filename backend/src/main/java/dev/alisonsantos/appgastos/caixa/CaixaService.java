package dev.alisonsantos.appgastos.caixa;

import dev.alisonsantos.appgastos.conta.TipoConta;
import dev.alisonsantos.appgastos.comum.PaginaResponse;
import dev.alisonsantos.appgastos.comum.RecursoNaoEncontradoException;
import dev.alisonsantos.appgastos.comum.RegraNegocioException;
import dev.alisonsantos.appgastos.divisao.Rateio;
import dev.alisonsantos.appgastos.edicao.EdicaoTransacaoResponse;
import dev.alisonsantos.appgastos.edicao.PropagadorParcelas;
import dev.alisonsantos.appgastos.escopo.EscopoPessoa;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.PessoaService;
import dev.alisonsantos.appgastos.transacao.OrigemDescricao;
import dev.alisonsantos.appgastos.transacao.OrigemPessoa;
import dev.alisonsantos.appgastos.transacao.Transacao;
import dev.alisonsantos.appgastos.transacao.TransacaoRepository;
import dev.alisonsantos.appgastos.transacao.TransacaoResponse;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A caixa de entrada: os gastos que precisam da sua revisão.
 *
 * Um gasto está na caixa quando AINDA NÃO FOI REVISADO e:
 *   - está SEM DONO (cartão compartilhado ou conta sem dono), ou
 *   - está SEM LEGENDA (nenhuma regra reconheceu, e você não deu nome à mão), ou
 *   - foi mandada de volta pelo "Voltar para a caixa" (REVISAO_MANUAL), mesmo com dono e nome.
 *
 * Ele sai quando você escolhe o dono ou confirma. Nas compras parceladas,
 * a ação vale para todas as parcelas, e as futuras já chegam revisadas.
 */
@Service
public class CaixaService {

    private static final ZoneId FUSO_BRASIL = ZoneId.of("America/Sao_Paulo");
    private static final int TAMANHO_MAXIMO = 200;

    private final TransacaoRepository transacaoRepository;
    private final PessoaService pessoaService;
    private final PropagadorParcelas propagadorParcelas;
    private final EscopoPessoa escopo;

    public CaixaService(TransacaoRepository transacaoRepository, PessoaService pessoaService,
                        PropagadorParcelas propagadorParcelas, EscopoPessoa escopo) {
        this.transacaoRepository = transacaoRepository;
        this.pessoaService = pessoaService;
        this.propagadorParcelas = propagadorParcelas;
        this.escopo = escopo;
    }

    // ------------------------------------------------------------------
    // Consulta
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public PaginaResponse<ItemCaixaResponse> listar(MotivoPendencia motivo, int pagina, int tamanho) {
        int tamanhoSeguro = Math.min(Math.max(tamanho, 1), TAMANHO_MAXIMO);
        Pageable paginacao = PageRequest.of(Math.max(pagina, 0), tamanhoSeguro,
                Sort.by(Sort.Direction.DESC, "dataTransacao").and(Sort.by(Sort.Direction.DESC, "id")));

        return PaginaResponse.de(transacaoRepository.findAll(pendentesDoEscopo(motivo), paginacao)
                .map(ItemCaixaResponse::de));
    }

    @Transactional(readOnly = true)
    public ResumoCaixaResponse resumo() {
        // Os contadores (e os badges do menu) usam o mesmo filtro da lista, com o escopo da pessoa
        return new ResumoCaixaResponse(
                transacaoRepository.count(pendentesDoEscopo(null)),
                transacaoRepository.count(pendentesDoEscopo(MotivoPendencia.SEM_DONO)),
                transacaoRepository.count(pendentesDoEscopo(MotivoPendencia.SEM_LEGENDA)),
                transacaoRepository.count(pendentesDoEscopo(MotivoPendencia.REVISAO_MANUAL)));
    }

    // ------------------------------------------------------------------
    // Ações
    // ------------------------------------------------------------------

    /** O clique no botão da pessoa: define o dono (à mão) e tira da caixa. */
    @Transactional
    public ResultadoConfirmacao definirDono(Long id, Long pessoaId) {
        Transacao transacao = encontrar(id);
        if (!transacao.isContaNosGastos()) {
            throw new RegraNegocioException("Só gastos têm dono. Esta transação é " + transacao.getTipoLancamento() + ".");
        }

        escopo.exigirEditavel(transacao);

        Pessoa pessoa = pessoaService.encontrar(pessoaId);
        if (!pessoa.isAtivo()) {
            throw new RegraNegocioException("A pessoa \"" + pessoa.getNome() + "\" está desativada.");
        }

        List<Transacao> parcelas = escopo.soEditaveis(transacao, propagadorParcelas.parcelasDaMesmaCompra(transacao));
        for (Transacao parcela : parcelas) {
            parcela.definirPessoa(pessoa, OrigemPessoa.MANUAL);
            parcela.marcarRevisada();
        }
        // Passou a compra para outra pessoa? Ela sai do escopo de quem clicou e volta para a Caixa da família
        escopo.devolverSeSaiuDoEscopo(parcelas);
        return new ResultadoConfirmacao(parcelas.size(), List.of());
    }

    /**
     * Confirma uma compra só. Se for de outra pessoa (ou de mês publicado), quem não vê a família
     * recebe o erro (404 ou 422); no lote, a mesma compra vira só um aviso.
     */
    @Transactional
    public ResultadoConfirmacao confirmarUma(Long id) {
        transacaoRepository.findById(id).ifPresent(escopo::exigirEditavel);
        return confirmar(List.of(id));
    }

    /** Confirma uma ou várias compras como estão. Só as que têm dono (ou estão divididas) podem ser confirmadas. */
    @Transactional
    public ResultadoConfirmacao confirmar(List<Long> ids) {
        Set<Transacao> confirmadas = new LinkedHashSet<>();
        List<String> avisos = new ArrayList<>();

        for (Long id : new LinkedHashSet<>(ids)) {
            Transacao transacao = transacaoRepository.findById(id).orElse(null);
            if (transacao == null || !podeMexer(transacao)) {
                // Compra de outra pessoa (ou de mês publicado) responde igual a "não existe"
                avisos.add("Transação " + id + ": não encontrada.");
                continue;
            }
            // Compra dividida não tem dono único (pessoa = null), mas já tem
            // quem paga cada parte: pode confirmar. Exigir um dono aqui
            // forçaria escolher uma pessoa e desfaria a divisão.
            if (transacao.isContaNosGastos() && transacao.getPessoa() == null && !transacao.isDividida()) {
                avisos.add("Transação " + id + " (" + transacao.getDescricaoExibicao()
                        + "): escolha o dono antes de confirmar.");
                continue;
            }
            for (Transacao parcela : escopo.soEditaveis(transacao, propagadorParcelas.parcelasDaMesmaCompra(transacao))) {
                parcela.marcarRevisada();
                confirmadas.add(parcela);
            }
        }
        return new ResultadoConfirmacao(confirmadas.size(), avisos);
    }

    /**
     * Desfaz o Confirmar: a compra volta a ser "não revisada". Segue a mesma
     * regra do confirmar: se for parcelada, vale para todas as parcelas da mesma compra.
     *
     * Liga a marca "revisar de novo": a compra reaparece na caixa mesmo que já tenha
     * dono e nome (sem nenhuma pendência). Confirmar ou escolher o dono desliga a marca.
     */
    @Transactional
    public EdicaoTransacaoResponse voltarParaCaixa(Long id) {
        Transacao transacao = encontrar(id);
        if (!transacao.isContaNosGastos()) {
            throw new RegraNegocioException("Só gastos passam pela caixa. Esta transação é " + transacao.getTipoLancamento() + ".");
        }

        escopo.exigirEditavel(transacao);

        List<Transacao> parcelas = escopo.soEditaveis(transacao, propagadorParcelas.parcelasDaMesmaCompra(transacao));
        parcelas.forEach(Transacao::desmarcarRevisada);
        return new EdicaoTransacaoResponse(parcelas.size(), parcelas.stream().map(TransacaoResponse::de).toList());
    }

    /** Limpeza do histórico: confirma todos os gastos até a data, inclusive. */
    @Transactional
    public ResultadoConfirmacao confirmarAte(LocalDate data) {
        Instant limite = data.plusDays(1).atStartOfDay(FUSO_BRASIL).toInstant();
        int quantidade = transacaoRepository.marcarRevisadasAntesDe(limite, Instant.now());
        return new ResultadoConfirmacao(quantidade, List.of());
    }

    // ------------------------------------------------------------------
    // Apoio
    // ------------------------------------------------------------------

    /**
     * O filtro da caixa de entrada. Mesma regra do MotivoPendencia.de(...),
     * só que escrita como consulta ao banco.
     */
    private Specification<Transacao> pendentes(MotivoPendencia motivo) {
        return (root, query, cb) -> {
            // Só compras do CARTÃO DE CRÉDITO: a conta corrente não entra no
            // fechamento, então não precisa de dono.
            Predicate gastoNaoRevisado = cb.and(
                    cb.equal(root.get("conta").get("tipo"), TipoConta.CARTAO_CREDITO),
                    cb.isTrue(root.<Boolean>get("contaNosGastos")),
                    cb.isFalse(root.<Boolean>get("revisada")));

            // Sem dono e sem divisão (a divisão, manual ou por regra, também resolve o dono)
            Predicate semDono = cb.and(
                    cb.isNull(root.get("pessoa")),
                    cb.isEmpty(root.<List<Rateio>>get("rateios")));
            Predicate semLegenda = cb.and(
                    cb.isNull(root.get("regra")),
                    cb.notEqual(root.get("origemDescricao"), OrigemDescricao.MANUAL));

            // Mandada de volta pelo "Voltar para a caixa": aparece mesmo sem pendência
            Predicate revisaoManual = cb.isTrue(root.<Boolean>get("revisarDeNovo"));

            Predicate pendencia;
            if (motivo == MotivoPendencia.SEM_DONO) {
                pendencia = semDono;
            } else if (motivo == MotivoPendencia.SEM_LEGENDA) {
                pendencia = semLegenda;
            } else if (motivo == MotivoPendencia.REVISAO_MANUAL) {
                pendencia = revisaoManual;
            } else {
                pendencia = cb.or(semDono, semLegenda, revisaoManual);
            }
            return cb.and(gastoNaoRevisado, pendencia);
        };
    }

    /** A mesma Caixa, só com o que a pessoa logada enxerga (a família toda, se ela tiver essa permissão). */
    private Specification<Transacao> pendentesDoEscopo(MotivoPendencia motivo) {
        return pendentes(motivo).and(escopo.filtro());
    }

    /** O pedido em lote ("confirmar estas"): a compra precisa ser editável por quem pediu. */
    private boolean podeMexer(Transacao transacao) {
        try {
            escopo.exigirEditavel(transacao);
            return true;
        } catch (RecursoNaoEncontradoException | RegraNegocioException e) {
            return false;
        }
    }

    private Transacao encontrar(Long id) {
        Transacao transacao = transacaoRepository.findById(id)
                .orElseThrow(() -> RecursoNaoEncontradoException.de("Transação", id));
        escopo.exigirVisivel(transacao);
        return transacao;
    }
}
