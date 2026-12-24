package dev.alisonsantos.appgastos.conciliacao;

import dev.alisonsantos.appgastos.caixa.CaixaService;
import dev.alisonsantos.appgastos.caixa.ResultadoConfirmacao;
import dev.alisonsantos.appgastos.comum.RecursoNaoEncontradoException;
import dev.alisonsantos.appgastos.comum.RegraNegocioException;
import dev.alisonsantos.appgastos.divisao.DivisaoRequest;
import dev.alisonsantos.appgastos.divisao.DivisaoService;
import dev.alisonsantos.appgastos.edicao.EdicaoTransacaoRequest;
import dev.alisonsantos.appgastos.edicao.EdicaoTransacaoService;
import dev.alisonsantos.appgastos.edicao.PropagadorParcelas;
import dev.alisonsantos.appgastos.transacao.Transacao;
import dev.alisonsantos.appgastos.transacao.TransacaoRepository;
import dev.alisonsantos.appgastos.transacao.TransacaoResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * O salvar único do editor de transação.
 *
 * Não tem regra de negócio própria: só chama, na ordem, os services que já
 * existem (edição, divisão e o confirmar da caixa). Como o método é @Transactional,
 * os services chamados entram NA MESMA transação do banco (é como o
 * Propagation.REQUIRED do Spring): se uma parte lançar erro, nada é gravado.
 */
@Service
public class SalvarTransacaoService {

    private final TransacaoRepository transacaoRepository;
    private final EdicaoTransacaoService edicaoService;
    private final DivisaoService divisaoService;
    private final CaixaService caixaService;
    private final PropagadorParcelas propagadorParcelas;

    public SalvarTransacaoService(TransacaoRepository transacaoRepository,
                                  EdicaoTransacaoService edicaoService,
                                  DivisaoService divisaoService,
                                  CaixaService caixaService,
                                  PropagadorParcelas propagadorParcelas) {
        this.transacaoRepository = transacaoRepository;
        this.edicaoService = edicaoService;
        this.divisaoService = divisaoService;
        this.caixaService = caixaService;
        this.propagadorParcelas = propagadorParcelas;
    }

    @Transactional
    public SalvarTransacaoResponse salvar(Long id, SalvarTransacaoRequest pedido) {
        Transacao transacao = transacaoRepository.findById(id)
                .orElseThrow(() -> RecursoNaoEncontradoException.de("Transação", id));

        boolean temEdicao = pedido.descricao() != null || pedido.categoria() != null
                || pedido.observacao() != null || pedido.contaNosGastos() != null;
        boolean temDestino = pedido.destino() != null;

        if (!temEdicao && !temDestino && !pedido.confirmar()) {
            throw new RegraNegocioException("Nada mudou.");
        }

        // 1. Nome, categoria, observação, classificação e (se for um dono) o dono
        if (temEdicao || (temDestino && pedido.destino().tipo() == DestinoRequest.Tipo.DONO)) {
            edicaoService.editar(id, pedidoDeEdicao(pedido));
        }

        // 2. Divisão: vem depois da edição, para a divisão ser a palavra final sobre o dono
        if (temDestino && pedido.destino().tipo() == DestinoRequest.Tipo.DIVISAO) {
            divisaoService.dividir(id, pedidoDeDivisao(pedido));
        }

        // 3. Confirmar: a mesma regra da caixa (vale para as parcelas, aceita compra dividida)
        if (pedido.confirmar()) {
            ResultadoConfirmacao resultado = caixaService.confirmar(List.of(id));
            if (!resultado.avisos().isEmpty()) {
                // O confirmar da caixa só "avisa"; aqui o aviso precisa virar erro para desfazer tudo
                throw new RegraNegocioException(String.join(" ", resultado.avisos()));
            }
        }

        List<Transacao> alvos = pedido.devePropagar() || pedido.confirmar()
                ? propagadorParcelas.parcelasDaMesmaCompra(transacao)
                : List.of(transacao);
        return new SalvarTransacaoResponse(alvos.size(),
                alvos.stream().map(TransacaoResponse::de).toList(), pedido.confirmar());
    }

    private EdicaoTransacaoRequest pedidoDeEdicao(SalvarTransacaoRequest pedido) {
        boolean restaurarCategoria = pedido.categoria() != null && pedido.categoria().isBlank();
        String categoria = pedido.categoria() == null || restaurarCategoria ? null : pedido.categoria();

        Long pessoaId = null;
        if (pedido.destino() != null && pedido.destino().tipo() == DestinoRequest.Tipo.DONO) {
            pessoaId = pedido.destino().pessoaId();
            if (pessoaId == null) {
                throw new RegraNegocioException("Informe a pessoa do destino DONO.");
            }
        }

        return new EdicaoTransacaoRequest(
                pedido.descricao(), null,
                categoria, restaurarCategoria ? Boolean.TRUE : null,
                pessoaId, null,
                null, pedido.contaNosGastos(), null,
                pedido.observacao(),
                pedido.propagarParcelas());
    }

    private DivisaoRequest pedidoDeDivisao(SalvarTransacaoRequest pedido) {
        DestinoRequest destino = pedido.destino();
        if (destino.modo() == null || destino.partes() == null) {
            throw new RegraNegocioException("Informe o modo e as partes da divisão.");
        }
        return new DivisaoRequest(destino.modo(), destino.partes(), pedido.propagarParcelas());
    }
}
