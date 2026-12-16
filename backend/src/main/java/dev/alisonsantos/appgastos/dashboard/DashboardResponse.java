package dev.alisonsantos.appgastos.dashboard;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * Tudo o que a tela do dashboard mostra, numa resposta só.
 *
 * Os valores são das compras do CARTÃO, pelo mês da fatura (o mesmo
 * critério do fechamento). Com uma pessoa escolhida, cada valor é só a
 * parte dela (as divisões já repartidas).
 *
 * @param faturaAberta  alguma fatura do mês ainda está aberta (as compras continuam
 *                      chegando: o total e a comparação são "até agora")
 * @param evolucao      os 12 meses até a competência (o mais antigo primeiro)
 * @param comprometido  os 12 meses seguintes: o que já está lançado nas
 *                      faturas futuras + as parcelas que ainda vão cair
 */
public record DashboardResponse(
        YearMonth competencia,
        Long pessoaId,
        boolean faturaAberta,
        BigDecimal total,
        BigDecimal totalMesAnterior,
        List<ValorCategoria> categorias,
        List<ValorMes> evolucao,
        List<ValorPessoa> porPessoa,
        List<ValorCartao> porCartao,
        List<ValorMes> comprometido,
        BigDecimal totalComprometido,
        List<CompraParcelada> parceladas
) {

    /** Uma categoria no mês, com o mesmo número do mês anterior para comparar. */
    public record ValorCategoria(String categoria, BigDecimal total, BigDecimal totalMesAnterior, int quantidade) {
    }

    public record ValorMes(YearMonth competencia, BigDecimal total) {
    }

    /** @param pessoaId null = sem dono */
    public record ValorPessoa(Long pessoaId, String nome, String cor, BigDecimal total) {
    }

    /** @param cartao os 4 últimos dígitos (null = lançamento da conta sem cartão) */
    public record ValorCartao(Long contaId, String conta, String cartao, BigDecimal total) {
    }

    /**
     * Uma compra parcelada que ainda tem parcelas depois da competência.
     *
     * @param parcelaAtual      a parcela que cai na competência (0 = começa depois)
     * @param restante          a soma das parcelas que ainda vão cair (depois da competência)
     * @param termina           o mês da fatura da última parcela
     */
    public record CompraParcelada(String descricao, String pessoas, String conta, String cartao,
                                  int parcelaAtual, int parcelaTotal, BigDecimal valorParcela,
                                  int parcelasRestantes, BigDecimal restante, YearMonth termina) {
    }
}
