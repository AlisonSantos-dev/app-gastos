package dev.alisonsantos.appgastos.conta;

import dev.alisonsantos.appgastos.escopo.EscopoPessoa;
import dev.alisonsantos.appgastos.cartao.Cartao;
import dev.alisonsantos.appgastos.cartao.CartaoRepository;
import dev.alisonsantos.appgastos.comum.RecursoNaoEncontradoException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lista as contas com os seus cartões.
 *
 * Busca as contas e os cartões em duas consultas e junta em memória,
 * em vez de uma consulta de cartões para cada conta.
 */
@Service
public class ContaConsultaService {

    private final ContaRepository contaRepository;
    private final CartaoRepository cartaoRepository;
    private final EscopoPessoa escopo;

    public ContaConsultaService(ContaRepository contaRepository, CartaoRepository cartaoRepository,
                                EscopoPessoa escopo) {
        this.contaRepository = contaRepository;
        this.cartaoRepository = cartaoRepository;
        this.escopo = escopo;
    }

    @Transactional(readOnly = true)
    public List<ContaResponse> listar() {
        List<Cartao> todos = cartaoRepository.findAll();
        // Quem não vê a família toda só recebe os cartões da própria pessoa (e as contas de crédito deles)
        Set<Long> visiveis = escopo.cartoesVisiveis(todos);
        Map<Long, List<Cartao>> cartoesPorConta = todos.stream()
                .filter(cartao -> visiveis == null || visiveis.contains(cartao.getId()))
                .collect(Collectors.groupingBy(cartao -> cartao.getConta().getId()));

        return contaRepository.findAll(Sort.by("banco", "nome")).stream()
                .filter(conta -> visiveis == null || cartoesPorConta.containsKey(conta.getId()))
                .map(conta -> montar(conta, cartoesPorConta.getOrDefault(conta.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public ContaResponse buscar(Long id) {
        Conta conta = contaRepository.findById(id)
                .orElseThrow(() -> RecursoNaoEncontradoException.de("Conta", id));
        List<Cartao> todos = cartaoRepository.findAll();
        Set<Long> visiveis = escopo.cartoesVisiveis(todos);
        List<Cartao> cartoes = todos.stream()
                .filter(cartao -> cartao.getConta().getId().equals(id))
                .filter(cartao -> visiveis == null || visiveis.contains(cartao.getId()))
                .toList();
        if (visiveis != null && cartoes.isEmpty()) {
            throw RecursoNaoEncontradoException.de("Conta", id);
        }
        return montar(conta, cartoes);
    }

    private ContaResponse montar(Conta conta, List<Cartao> cartoes) {
        return new ContaResponse(
                conta.getId(),
                conta.getBanco(),
                conta.getNome(),
                conta.getTipo().name(),
                conta.isAtiva(),
                conta.getDonoPadrao() == null ? null : conta.getDonoPadrao().getNome(),
                cartoes.stream()
                        .sorted(Comparator.comparing(Cartao::getUltimosDigitos))
                        .map(this::resumir)
                        .toList());
    }

    private ContaResponse.CartaoResumo resumir(Cartao cartao) {
        return new ContaResponse.CartaoResumo(
                cartao.getId(),
                cartao.getUltimosDigitos(),
                cartao.getApelido(),
                cartao.getTipo() == null ? null : cartao.getTipo().name(),
                cartao.getModoDono().name(),
                cartao.getDonoPadrao() == null ? null : cartao.getDonoPadrao().getNome(),
                cartao.getStatus().name());
    }
}
