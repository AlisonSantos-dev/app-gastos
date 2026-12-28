package dev.alisonsantos.appgastos.acesso;

/**
 * As telas do app, na ordem em que aparecem na tela de perfis.
 * Cada tela tem permissões próprias (ver, editar). As duas últimas são "especiais":
 * não são telas de verdade, mas poderes que atravessam o app.
 */
public enum Tela {
    DASHBOARD("Dashboard"),
    CAIXA("Caixa de entrada"),
    TRANSACOES("Cartão de crédito"),
    CONTA_CORRENTE("Conta corrente"),
    FECHAMENTO("Fechamento"),
    RECEBIMENTOS("Recebimentos"),
    CONTESTACOES("Contestações"),
    MEUS_MESES("Meus meses (área do membro)"),
    CADASTROS("Cadastros"),
    ACESSO("Acesso (perfis e usuários)"),
    DADOS("Dados da família");

    private final String rotulo;

    Tela(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }
}
