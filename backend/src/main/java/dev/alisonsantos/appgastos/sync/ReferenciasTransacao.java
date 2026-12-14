package dev.alisonsantos.appgastos.sync;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Cuida das tabelas que APONTAM para uma transação, quando ela vai ser apagada.
 *
 *   conta_fixa_mes.transacao_id  o pagamento da conta fixa achado no extrato
 *   recebimento.transacao_id     o Pix recebido que pagou o mês de alguém
 *   contestacao.transacao_id     a compra que alguém disse "não é minha"
 *
 * Sem isso, apagar uma pendente que já estava ligada a uma conta fixa
 * (ex.: o pagamento da Copel ainda pendente no extrato) dava erro de chave
 * estrangeira, e a sincronização daquela conta falhava todo dia.
 *
 * Usa SQL direto (JdbcTemplate) porque são só três UPDATEs simples. Ele
 * roda DENTRO da mesma transação do banco do sync (@Transactional de quem
 * chama): ou tudo é gravado, ou nada.
 */
@Component
public class ReferenciasTransacao {

    private final JdbcTemplate jdbc;

    public ReferenciasTransacao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** A pendente virou a confirmada: tudo que apontava para uma passa a apontar para a outra. */
    public void transferir(Long deTransacaoId, Long paraTransacaoId) {
        jdbc.update("UPDATE conta_fixa_mes SET transacao_id = ? WHERE transacao_id = ?",
                paraTransacaoId, deTransacaoId);
        jdbc.update("UPDATE recebimento SET transacao_id = ? WHERE transacao_id = ?",
                paraTransacaoId, deTransacaoId);
        jdbc.update("UPDATE contestacao SET transacao_id = ? WHERE transacao_id = ?",
                paraTransacaoId, deTransacaoId);
    }

    /**
     * A pendente sumiu e não tem par (ex.: compra cancelada). O pagamento da
     * conta fixa e o recebimento continuam registrados, só perdem o vínculo
     * com o extrato. A contestação guarda só o id (sem chave estrangeira),
     * então fica como está.
     */
    public void soltar(Long transacaoId) {
        jdbc.update("UPDATE conta_fixa_mes SET transacao_id = NULL WHERE transacao_id = ?", transacaoId);
        jdbc.update("UPDATE recebimento SET transacao_id = NULL WHERE transacao_id = ?", transacaoId);
    }
}
