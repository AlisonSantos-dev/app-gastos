package dev.alisonsantos.appgastos.contestacao;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;

public record ContestacaoResponse(
        Long id,
        Long pessoaId,
        String pessoa,
        YearMonth competencia,
        Long transacaoId,
        String descricao,
        BigDecimal valor,
        String motivo,
        String status,
        String resposta,
        Instant criadoEm,
        Instant resolvidoEm
) {

    static ContestacaoResponse de(Contestacao c) {
        return new ContestacaoResponse(c.getId(), c.getPessoa().getId(), c.getPessoa().getNome(),
                c.getCompetencia(), c.getTransacaoId(), c.getDescricao(), c.getValor(), c.getMotivo(),
                c.getStatus().name(), c.getResposta(), c.getCriadoEm(), c.getResolvidoEm());
    }
}
