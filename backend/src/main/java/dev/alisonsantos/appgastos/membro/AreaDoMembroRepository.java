package dev.alisonsantos.appgastos.membro;

import dev.alisonsantos.appgastos.fechamento.ItemFechamento;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * As consultas da área do membro.
 *
 * Repository (e não JpaRepository): só leitura, e só os métodos abaixo.
 * Não tem save, delete nem findAll: a área do membro não altera nada, e
 * não existe nenhum método que traga dados de outra pessoa.
 *
 * TODAS as consultas filtram pela pessoa E só olham meses PUBLICADOS
 * (os itens só existem para meses publicados: é a foto do fechamento).
 */
public interface AreaDoMembroRepository extends Repository<ItemFechamento, Long> {

    /** O total da pessoa em cada mês publicado. */
    @Query("""
            SELECT f.competencia AS competencia, f.publicadoEm AS publicadoEm, SUM(i.valor) AS total
            FROM ItemFechamento i
            JOIN i.fechamento f
            WHERE i.pessoa.id = :pessoaId
            GROUP BY f.competencia, f.publicadoEm
            ORDER BY f.competencia DESC
            """)
    List<TotalDoMes> totaisPorMes(@Param("pessoaId") Long pessoaId);

    /** As linhas da pessoa num mês publicado. */
    @Query("""
            SELECT i FROM ItemFechamento i
            JOIN FETCH i.fechamento f
            WHERE i.pessoa.id = :pessoaId
              AND f.competencia = :competencia
            ORDER BY i.origem, i.data
            """)
    List<ItemFechamento> itensDoMes(@Param("pessoaId") Long pessoaId, @Param("competencia") LocalDate competencia);

    /** Quando o mês foi publicado (vazio = não publicado). */
    @Query("SELECT f.publicadoEm FROM Fechamento f WHERE f.competencia = :competencia")
    Optional<Instant> publicadoEm(@Param("competencia") LocalDate competencia);

    interface TotalDoMes {
        LocalDate getCompetencia();

        Instant getPublicadoEm();

        BigDecimal getTotal();
    }
}
