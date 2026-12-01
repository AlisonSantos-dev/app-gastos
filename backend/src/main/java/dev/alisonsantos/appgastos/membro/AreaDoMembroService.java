package dev.alisonsantos.appgastos.membro;

import dev.alisonsantos.appgastos.comum.RecursoNaoEncontradoException;
import dev.alisonsantos.appgastos.contafixa.ContaFixaMesRepository;
import dev.alisonsantos.appgastos.contafixa.ContaFixaMesResponse;
import dev.alisonsantos.appgastos.contafixa.GrupoVisivel;
import dev.alisonsantos.appgastos.contafixa.GrupoVisivelRepository;
import dev.alisonsantos.appgastos.contafixa.VisibilidadeContas;
import dev.alisonsantos.appgastos.fechamento.ItemFechamento;
import dev.alisonsantos.appgastos.fechamento.ItemFechamentoResponse;
import dev.alisonsantos.appgastos.fechamento.LinhaFechamento;
import dev.alisonsantos.appgastos.fechamento.OrigemItem;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.recebimento.Recebimento;
import dev.alisonsantos.appgastos.recebimento.RecebimentoRepository;
import dev.alisonsantos.appgastos.recebimento.RecebimentoResponse;
import dev.alisonsantos.appgastos.recebimento.SituacaoRecebimento;
import dev.alisonsantos.appgastos.seguranca.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A área do membro: o que a pessoa logada pode ver, e só isso.
 *
 * A pessoa vem do UsuarioAtual (do token), nunca de um parâmetro.
 * Os meses só aparecem depois de PUBLICADOS: o membro vê a foto
 * congelada, e não a prévia que ainda pode mudar.
 */
@Service
public class AreaDoMembroService {

    private static final ZoneId FUSO_BRASIL = ZoneId.of("America/Sao_Paulo");

    private final UsuarioAtual usuarioAtual;
    private final AreaDoMembroRepository repository;
    private final RecebimentoRepository recebimentoRepository;
    private final ContaFixaMesRepository contaFixaMesRepository;
    private final GrupoVisivelRepository grupoVisivelRepository;

    public AreaDoMembroService(UsuarioAtual usuarioAtual, AreaDoMembroRepository repository,
                               RecebimentoRepository recebimentoRepository,
                               ContaFixaMesRepository contaFixaMesRepository,
                               GrupoVisivelRepository grupoVisivelRepository) {
        this.usuarioAtual = usuarioAtual;
        this.repository = repository;
        this.recebimentoRepository = recebimentoRepository;
        this.contaFixaMesRepository = contaFixaMesRepository;
        this.grupoVisivelRepository = grupoVisivelRepository;
    }

    /** Os meses publicados, com o devido, o pago e o saldo de cada um. */
    @Transactional(readOnly = true)
    public List<MesDoMembroResponse> meses() {
        Pessoa pessoa = usuarioAtual.pessoa();
        Map<YearMonth, BigDecimal> recebidos = recebidosPorMes(pessoa.getId());

        return repository.totaisPorMes(pessoa.getId()).stream()
                .map(mes -> {
                    YearMonth competencia = YearMonth.from(mes.getCompetencia());
                    return resumo(competencia, mes.getPublicadoEm(), mes.getTotal(),
                            recebidos.getOrDefault(competencia, BigDecimal.ZERO));
                })
                .toList();
    }

    /** Um mês publicado em detalhe: as linhas dele e os pagamentos que ele fez. */
    @Transactional(readOnly = true)
    public DetalheMesMembroResponse mes(YearMonth competencia) {
        Pessoa pessoa = usuarioAtual.pessoa();
        Instant publicadoEm = repository.publicadoEm(competencia.atDay(1))
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "O mês " + competencia + " ainda não foi publicado."));

        List<LinhaFechamento> linhas = repository.itensDoMes(pessoa.getId(), competencia.atDay(1)).stream()
                .map(ItemFechamento::paraLinha)
                .toList();
        List<Recebimento> recebimentos = recebimentoRepository.findByCompetenciaOrderByDataAsc(competencia.atDay(1))
                .stream()
                .filter(r -> r.getPessoa().getId().equals(pessoa.getId()))
                .toList();

        BigDecimal devido = somar(linhas, null);
        BigDecimal recebido = recebimentos.stream().map(Recebimento::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);

        return new DetalheMesMembroResponse(
                resumo(competencia, publicadoEm, devido, recebido),
                somar(linhas, OrigemItem.CARTAO),
                somar(linhas, OrigemItem.CONTA_CORRENTE),
                somar(linhas, OrigemItem.CONTA_FIXA),
                linhas.stream().map(ItemFechamentoResponse::de).toList(),
                recebimentos.stream().map(RecebimentoResponse::de).toList());
    }

    /**
     * As contas fixas do mês que a pessoa pode ver: as dos grupos liberados
     * para ela e as que ela paga (sozinha ou em divisão).
     */
    @Transactional(readOnly = true)
    public List<ContaFixaMesResponse> contasFixas(YearMonth competencia) {
        Pessoa pessoa = usuarioAtual.pessoa();
        Set<String> grupos = grupoVisivelRepository.findByPessoaId(pessoa.getId()).stream()
                .map(GrupoVisivel::getGrupo)
                .collect(Collectors.toSet());
        LocalDate hoje = LocalDate.now(FUSO_BRASIL);

        return contaFixaMesRepository.findByCompetencia(competencia.atDay(1)).stream()
                .filter(mes -> VisibilidadeContas.podeVer(mes.getContaFixa(), pessoa, grupos))
                .map(mes -> ContaFixaMesResponse.de(mes, hoje))
                .toList();
    }

    // ------------------------------------------------------------------
    // Apoio
    // ------------------------------------------------------------------

    private MesDoMembroResponse resumo(YearMonth competencia, Instant publicadoEm, BigDecimal devido, BigDecimal recebido) {
        return new MesDoMembroResponse(competencia, publicadoEm, devido, recebido, devido.subtract(recebido),
                SituacaoRecebimento.de(devido, recebido).name());
    }

    private Map<YearMonth, BigDecimal> recebidosPorMes(Long pessoaId) {
        Map<YearMonth, BigDecimal> recebidos = new HashMap<>();
        recebimentoRepository.recebidosPorPessoaEMes().stream()
                .filter(r -> r.getPessoaId().equals(pessoaId))
                .forEach(r -> recebidos.merge(YearMonth.from(r.getCompetencia()), r.getTotal(), BigDecimal::add));
        return recebidos;
    }

    private BigDecimal somar(List<LinhaFechamento> linhas, OrigemItem origem) {
        return linhas.stream()
                .filter(l -> origem == null || l.origem() == origem)
                .map(LinhaFechamento::valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
