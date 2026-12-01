package dev.alisonsantos.appgastos.contestacao;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface ContestacaoRepository extends JpaRepository<Contestacao, Long> {

    @EntityGraph(attributePaths = "pessoa")
    List<Contestacao> findByStatusOrderByCriadoEmAsc(StatusContestacao status);

    @EntityGraph(attributePaths = "pessoa")
    List<Contestacao> findByPessoaIdOrderByCriadoEmDesc(Long pessoaId);

    boolean existsByPessoaIdAndTransacaoIdAndStatus(Long pessoaId, Long transacaoId, StatusContestacao status);

    /**
     * As linhas PUBLICADAS desta pessoa com esta compra, da mais recente
     * para a mais antiga. Se não tiver nenhuma, a compra não é dela (ou o
     * mês não foi publicado), e ela não pode contestar.
     */
    @Query("""
            SELECT f.competencia AS competencia, i.descricao AS descricao, i.valor AS valor
            FROM ItemFechamento i
            JOIN i.fechamento f
            WHERE i.pessoa.id = :pessoaId
              AND i.transacaoId = :transacaoId
            ORDER BY f.competencia DESC
            """)
    List<LinhaPublicada> linhasPublicadas(@Param("pessoaId") Long pessoaId, @Param("transacaoId") Long transacaoId);

    interface LinhaPublicada {
        LocalDate getCompetencia();

        String getDescricao();

        BigDecimal getValor();
    }
}
