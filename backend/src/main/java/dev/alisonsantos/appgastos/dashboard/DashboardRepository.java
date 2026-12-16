package dev.alisonsantos.appgastos.dashboard;

import dev.alisonsantos.appgastos.transacao.Transacao;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * As consultas do dashboard. Só leitura (Repository, e não JpaRepository).
 */
public interface DashboardRepository extends Repository<Transacao, Long> {

    /**
     * As compras do cartão das faturas que vencem no período, com tudo o que
     * o dashboard usa (conta, cartão, dono e as partes das divisões) numa
     * consulta só, sem o problema do N+1.
     */
    @Query("""
            SELECT DISTINCT t FROM Transacao t
            JOIN FETCH t.fatura f
            JOIN FETCH t.conta
            LEFT JOIN FETCH t.cartao
            LEFT JOIN FETCH t.pessoa
            LEFT JOIN FETCH t.rateios r
            LEFT JOIN FETCH r.pessoa
            WHERE f.dataVencimento >= :inicio
              AND f.dataVencimento < :fim
              AND t.contaNosGastos = true
            """)
    List<Transacao> comprasDasFaturas(@Param("inicio") LocalDate inicio, @Param("fim") LocalDate fim);

    /** Alguma fatura que vence no período ainda está aberta (prevista, sem o total do banco)? */
    @Query("""
            SELECT CASE WHEN COUNT(f) > 0 THEN true ELSE false END
            FROM Fatura f
            WHERE f.pluggyBillId IS NULL
              AND f.status = dev.alisonsantos.appgastos.fatura.StatusFatura.ABERTA
              AND f.dataVencimento >= :inicio
              AND f.dataVencimento < :fim
            """)
    boolean temFaturaAberta(@Param("inicio") LocalDate inicio, @Param("fim") LocalDate fim);

    /**
     * A área do membro: as linhas do CARTÃO da pessoa nos meses PUBLICADOS.
     * Igual à área do membro, ele só vê a foto congelada do fechamento.
     */
    @Query("""
            SELECT f.competencia AS competencia, i.transacaoId AS transacaoId,
                   i.descricao AS descricao, i.valor AS valor
            FROM ItemFechamento i
            JOIN i.fechamento f
            WHERE i.pessoa.id = :pessoaId
              AND i.origem = dev.alisonsantos.appgastos.fechamento.OrigemItem.CARTAO
            """)
    List<ItemPublicado> itensPublicados(@Param("pessoaId") Long pessoaId);

    /** Os dados da compra por trás de cada linha publicada (categoria, cartão, parcela). */
    @Query("""
            SELECT t FROM Transacao t
            JOIN FETCH t.conta
            LEFT JOIN FETCH t.cartao
            WHERE t.id IN :ids
            """)
    List<Transacao> transacoes(@Param("ids") Collection<Long> ids);

    interface ItemPublicado {
        LocalDate getCompetencia();

        Long getTransacaoId();

        String getDescricao();

        BigDecimal getValor();
    }
}
