package dev.alisonsantos.appgastos.dashboard;

import dev.alisonsantos.appgastos.dashboard.DashboardRepository.ItemPublicado;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.seguranca.UsuarioAtual;
import dev.alisonsantos.appgastos.transacao.Transacao;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

/**
 * O dashboard: o do admin (ao vivo, com filtro por pessoa) e o do membro
 * (só os meses publicados, só a parte dele).
 */
@Service
public class DashboardService {

    /** Quantos meses antes da referência entram (os 12 da evolução e o mês anterior). */
    private static final int MESES_ANTES = CalculadoraDashboard.MESES;
    /** Quantos meses depois (as faturas futuras que já existem). */
    private static final int MESES_DEPOIS = CalculadoraDashboard.MESES + 1;

    private final DashboardRepository repository;
    private final FontePartes fonte;
    private final CalculadoraDashboard calculadora;
    private final UsuarioAtual usuarioAtual;

    public DashboardService(DashboardRepository repository, FontePartes fonte, CalculadoraDashboard calculadora,
                            UsuarioAtual usuarioAtual) {
        this.repository = repository;
        this.fonte = fonte;
        this.calculadora = calculadora;
        this.usuarioAtual = usuarioAtual;
    }

    /** O dashboard do admin: tudo o que existe agora (a prévia, não só o publicado). */
    @Transactional(readOnly = true)
    public DashboardResponse doAdmin(YearMonth referencia, Long pessoaId) {
        List<Transacao> compras = repository.comprasDasFaturas(
                referencia.minusMonths(MESES_ANTES).atDay(1),
                referencia.plusMonths(MESES_DEPOIS).atDay(1));
        boolean faturaAberta = repository.temFaturaAberta(referencia.atDay(1), referencia.plusMonths(1).atDay(1));
        return calculadora.calcular(fonte.dasTransacoes(compras), referencia, pessoaId, faturaAberta);
    }

    /**
     * O dashboard do membro: a pessoa vem do token (nunca de um parâmetro),
     * e só entram os meses publicados (um mês publicado nunca está "aberto").
     */
    @Transactional(readOnly = true)
    public DashboardResponse doMembro(YearMonth referencia) {
        Pessoa pessoa = usuarioAtual.pessoa();
        List<ItemPublicado> itens = repository.itensPublicados(pessoa.getId());
        List<Long> ids = itens.stream().map(ItemPublicado::getTransacaoId).filter(Objects::nonNull).distinct().toList();
        List<Transacao> transacoes = ids.isEmpty() ? List.of() : repository.transacoes(ids);
        return calculadora.calcular(fonte.dosItensPublicados(itens, transacoes, pessoa), referencia, pessoa.getId());
    }
}
