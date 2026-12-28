package dev.alisonsantos.appgastos.escopo;

import dev.alisonsantos.appgastos.acesso.Permissao;
import dev.alisonsantos.appgastos.cartao.Cartao;
import dev.alisonsantos.appgastos.comum.RecursoNaoEncontradoException;
import dev.alisonsantos.appgastos.comum.RegraNegocioException;
import dev.alisonsantos.appgastos.fatura.Fatura;
import dev.alisonsantos.appgastos.fechamento.FechamentoRepository;
import dev.alisonsantos.appgastos.seguranca.UsuarioAtual;
import dev.alisonsantos.appgastos.transacao.Transacao;
import dev.alisonsantos.appgastos.transacao.TransacaoRepository;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * O ESCOPO de quem está logado: vê os dados da família toda ou só os da própria pessoa?
 *
 * É o que o @PreAuthorize não consegue dizer. O @PreAuthorize responde "pode abrir esta tela?";
 * aqui se responde "QUAIS linhas dela?". Quem tem DADOS_FAMILIA_VER vê tudo; quem não tem vê só o
 * que é da sua pessoa (veja {@link VisibilidadeTransacao}).
 *
 * A pessoa vem SEMPRE do token (UsuarioAtual), nunca de parâmetro, como na área do membro.
 *
 * Fora de uma requisição (o sync agendado da Pluggy, por exemplo) não há ninguém logado e o escopo
 * é "tudo": o job é do sistema. Todo endpoint de /api/** exige login antes de chegar aqui.
 *
 * Uma compra de outra pessoa responde 404, igual a "não existe": não revela que ela existe.
 */
@Component
public class EscopoPessoa {

    private final UsuarioAtual usuarioAtual;
    private final FechamentoRepository fechamentoRepository;
    private final TransacaoRepository transacaoRepository;

    public EscopoPessoa(UsuarioAtual usuarioAtual, FechamentoRepository fechamentoRepository,
                        TransacaoRepository transacaoRepository) {
        this.usuarioAtual = usuarioAtual;
        this.fechamentoRepository = fechamentoRepository;
        this.transacaoRepository = transacaoRepository;
    }

    // ------------------------------------------------------------------
    // Quem é
    // ------------------------------------------------------------------

    /** O id da única pessoa que o usuário pode ver, ou null se ele vê a família toda. */
    public Long pessoaRestrita() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (!(autenticacao instanceof JwtAuthenticationToken)) {
            return null;
        }
        boolean veFamilia = autenticacao.getAuthorities().stream()
                .anyMatch(a -> Permissao.DADOS_FAMILIA_VER.name().equals(a.getAuthority()));
        return veFamilia ? null : usuarioAtual.pessoa().getId();
    }

    public boolean restrito() {
        return pessoaRestrita() != null;
    }

    // ------------------------------------------------------------------
    // Leitura
    // ------------------------------------------------------------------

    /** O filtro das listas de compras: sem restrição, não filtra nada. */
    public Specification<Transacao> filtro() {
        Long pessoaId = pessoaRestrita();
        return pessoaId == null ? Specification.unrestricted() : VisibilidadeTransacao.daPessoa(pessoaId);
    }

    /** Uma compra só: 404 se for de outra pessoa. */
    public void exigirVisivel(Transacao transacao) {
        Long pessoaId = pessoaRestrita();
        if (pessoaId != null && !VisibilidadeTransacao.enxerga(transacao, pessoaId)) {
            throw RecursoNaoEncontradoException.de("Transação", transacao.getId());
        }
    }

    /** A compra está no escopo de quem está logado? (quem vê a família toda enxerga todas) */
    public boolean enxerga(Transacao transacao) {
        Long pessoaId = pessoaRestrita();
        return pessoaId == null || VisibilidadeTransacao.enxerga(transacao, pessoaId);
    }

    /** Os cartões que a pessoa enxerga: os ligados a ela e os que têm compras dela. Null = todos. */
    public Set<Long> cartoesVisiveis(Collection<Cartao> todos) {
        Long pessoaId = pessoaRestrita();
        if (pessoaId == null) {
            return null;
        }
        Set<Long> ids = new HashSet<>(transacaoRepository.idsDeCartoesComComprasDe(pessoaId));
        todos.stream().filter(c -> VisibilidadeTransacao.cartaoLigadoA(c, pessoaId)).forEach(c -> ids.add(c.getId()));
        return ids;
    }

    // ------------------------------------------------------------------
    // Escrita
    // ------------------------------------------------------------------

    /**
     * Pode mexer nesta compra? Ela precisa estar no escopo (senão 404) e o mês dela não pode estar
     * publicado: depois que o mês é publicado, só quem vê a família altera as compras dele.
     */
    public void exigirEditavel(Transacao transacao) {
        Long pessoaId = pessoaRestrita();
        if (pessoaId == null) {
            return;
        }
        exigirVisivel(transacao);
        if (mesPublicado(transacao)) {
            throw new RegraNegocioException("O mês desta compra já foi publicado. "
                    + "Para contestar, use a área \"Meus meses\"; só quem vê os dados da família altera um mês publicado.");
        }
    }

    /**
     * As parcelas que a edição pode alcançar. A compra clicada já passou por exigirEditavel; das
     * irmãs, entram só as que a pessoa enxerga e cujo mês ainda não foi publicado (uma parcela de
     * janeiro já publicada não pode mudar porque se editou a de maio).
     */
    public List<Transacao> soEditaveis(Transacao principal, List<Transacao> parcelas) {
        Long pessoaId = pessoaRestrita();
        if (pessoaId == null) {
            return parcelas;
        }
        Map<LocalDate, Boolean> meses = new HashMap<>();
        List<Transacao> editaveis = new ArrayList<>();
        for (Transacao parcela : parcelas) {
            if (parcela.equals(principal)
                    || (VisibilidadeTransacao.enxerga(parcela, pessoaId) && !mesPublicado(parcela, meses))) {
                editaveis.add(parcela);
            }
        }
        return editaveis;
    }

    /**
     * Depois de mexer: se a pessoa deixou uma compra fora do próprio escopo (passou o dono para outra
     * pessoa, ou dividiu sem ela), a compra volta para a Caixa de quem vê a família, com a marca
     * "revisar de novo". Quem tem a família toda não passa por aqui.
     */
    public void devolverSeSaiuDoEscopo(Collection<Transacao> alvos) {
        Long pessoaId = pessoaRestrita();
        if (pessoaId == null) {
            return;
        }
        alvos.stream()
                .filter(t -> !VisibilidadeTransacao.enxerga(t, pessoaId))
                .forEach(Transacao::desmarcarRevisada);
    }

    // ------------------------------------------------------------------
    // Apoio
    // ------------------------------------------------------------------

    private boolean mesPublicado(Transacao transacao) {
        return mesPublicado(transacao, new HashMap<>());
    }

    /** O mês da compra é o da fatura (vencimento). Sem fatura (conta corrente) não há mês a publicar. */
    private boolean mesPublicado(Transacao transacao, Map<LocalDate, Boolean> memoria) {
        Fatura fatura = transacao.getFatura();
        if (fatura == null || fatura.getDataVencimento() == null) {
            return false;
        }
        LocalDate mes = YearMonth.from(fatura.getDataVencimento()).atDay(1);
        return memoria.computeIfAbsent(mes, fechamentoRepository::existsByCompetencia);
    }
}
