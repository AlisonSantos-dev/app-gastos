package dev.alisonsantos.appgastos.transacao;

import dev.alisonsantos.appgastos.conta.TipoConta;

import java.time.YearMonth;
import java.time.LocalDate;

/**
 * Os filtros da consulta de transações. Todos são opcionais:
 * só os preenchidos entram na consulta.
 *
 * @param contaId       só de uma conta
 * @param cartao        só de um cartão (os 4 últimos dígitos)
 * @param faturaId      só de uma fatura
 * @param tipo          só de um tipo (COMPRA, ESTORNO...)
 * @param somenteGastos só o que entra nos gastos
 * @param de            a partir desta data (horário de Brasília)
 * @param ate           até esta data, inclusive
 * @param texto         trecho da descrição do banco, do nome que você deu ou do estabelecimento
 * @param pessoaId      só as de uma pessoa (dona da compra ou com uma parte na divisão)
 * @param tipoConta     só do cartão de crédito ou só da conta corrente (nunca misturados na tela)
 * @param competencia   só as da fatura que vence neste mês (ex.: 2027-01 = compras de dezembro)
 * @param categoria     só as desta categoria (ex.: "Mercado"), sem diferenciar maiúsculas
 * @param semCategoria  só as que ainda não têm categoria (o "Sem categoria" do dashboard)
 */
public record TransacaoFiltro(
        Long contaId,
        String cartao,
        Long faturaId,
        TipoLancamento tipo,
        boolean somenteGastos,
        LocalDate de,
        LocalDate ate,
        String texto,
        Long pessoaId,
        TipoConta tipoConta,
        YearMonth competencia,
        String categoria,
        boolean semCategoria
) {
}
