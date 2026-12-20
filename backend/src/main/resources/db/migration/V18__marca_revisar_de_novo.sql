-- =====================================================================
-- V18: Marca "revisar de novo" (caixa de entrada)
--
-- Quando você usa "Voltar para a caixa" numa compra já confirmada, ela
-- precisa reaparecer na caixa mesmo que já tenha dono e nome (sem nenhuma
-- pendência). Esta marca diz isso: a caixa lista a compra enquanto ela
-- estiver ligada. Confirmar ou escolher o dono desliga a marca.
-- =====================================================================

ALTER TABLE transacao ADD COLUMN revisar_de_novo BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN transacao.revisar_de_novo IS 'Verdadeiro quando você mandou a compra voltar para a caixa de entrada (aparece lá mesmo sem pendência)';

-- Índice parcial: bem pequeno, só as compras marcadas.
CREATE INDEX idx_transacao_revisar_de_novo ON transacao (data_transacao)
    WHERE revisar_de_novo = TRUE;
