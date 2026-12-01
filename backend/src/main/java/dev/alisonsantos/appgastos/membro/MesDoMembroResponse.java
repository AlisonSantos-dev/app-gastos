package dev.alisonsantos.appgastos.membro;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;

/**
 * Um mês publicado, do ponto de vista do membro.
 *
 * @param devido   o total dele no fechamento
 * @param recebido o que ele já pagou deste mês
 * @param saldo    o que falta (negativo = pagou a mais)
 */
public record MesDoMembroResponse(
        YearMonth competencia,
        Instant publicadoEm,
        BigDecimal devido,
        BigDecimal recebido,
        BigDecimal saldo,
        String situacao
) {
}
