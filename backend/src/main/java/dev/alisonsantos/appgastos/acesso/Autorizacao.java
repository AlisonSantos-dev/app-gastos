package dev.alisonsantos.appgastos.acesso;

/**
 * As regras de acesso de cada endpoint, escritas uma vez só e usadas no
 * @PreAuthorize dos controllers (a checagem de verdade fica no BACKEND; o front
 * só esconde menu e rota por conveniência).
 *
 * Cada constante é uma expressão do Spring Security sobre as "authorities" do
 * usuário (as permissões, carregadas do banco a cada requisição).
 *
 * PR 1: as telas que mostram dados de várias pessoas exigem a permissão da tela E
 * também DADOS_FAMILIA_VER. É uma falha segura: enquanto o filtro por pessoa
 * (escopo) não existe nessas telas, ninguém vê dado alheio por engano.
 */
public final class Autorizacao {

    private Autorizacao() {
    }

    private static final String FAMILIA = "hasAuthority('DADOS_FAMILIA_VER')";

    // ---- uma permissão da tela (+ família) ----
    public static final String CAIXA_VER = "hasAuthority('CAIXA_VER') and " + FAMILIA;
    public static final String CAIXA_EDITAR = "hasAuthority('CAIXA_EDITAR') and " + FAMILIA;
    public static final String TRANSACOES_VER = "hasAuthority('TRANSACOES_VER') and " + FAMILIA;
    public static final String RECEBIMENTOS_VER = "hasAuthority('RECEBIMENTOS_VER') and " + FAMILIA;
    public static final String RECEBIMENTOS_EDITAR = "hasAuthority('RECEBIMENTOS_EDITAR') and " + FAMILIA;
    public static final String FECHAMENTO_EDITAR = "hasAuthority('FECHAMENTO_EDITAR') and " + FAMILIA;
    public static final String CONTESTACOES_VER = "hasAuthority('CONTESTACOES_VER') and " + FAMILIA;
    public static final String CONTESTACOES_EDITAR = "hasAuthority('CONTESTACOES_EDITAR') and " + FAMILIA;
    public static final String CADASTROS_VER = "hasAuthority('CADASTROS_VER') and " + FAMILIA;
    public static final String CADASTROS_EDITAR = "hasAuthority('CADASTROS_EDITAR') and " + FAMILIA;

    // ---- só a permissão (a tela é da própria pessoa) ----
    public static final String DASHBOARD_FAMILIA = "hasAuthority('DASHBOARD_VER') and " + FAMILIA;
    public static final String DASHBOARD_PROPRIO = "hasAuthority('DASHBOARD_VER')";
    public static final String MEUS_MESES_VER = "hasAuthority('MEUS_MESES_VER')";
    public static final String MEUS_MESES_EDITAR = "hasAuthority('MEUS_MESES_EDITAR')";
    public static final String ACESSO = "hasAuthority('ACESSO_ADMINISTRAR')";

    // ---- leituras que mais de uma tela usa (qualquer uma das permissões, + família) ----

    /** A listagem de compras: Caixa, Cartão de crédito e Conta corrente usam a mesma. */
    public static final String LER_TRANSACOES =
            "hasAnyAuthority('CAIXA_VER','TRANSACOES_VER','CONTA_CORRENTE_VER') and " + FAMILIA;

    /** Editar compra (nome, dono, divisão, salvar único): a Caixa e o Cartão de crédito usam o mesmo editor. */
    public static final String EDITAR_TRANSACOES =
            "hasAnyAuthority('CAIXA_EDITAR','TRANSACOES_EDITAR') and " + FAMILIA;

    /** A lista de pessoas alimenta filtros e editores de várias telas; o Acesso precisa dela para ligar usuário a pessoa. */
    public static final String LER_PESSOAS =
            "hasAuthority('ACESSO_ADMINISTRAR') or (hasAnyAuthority('CADASTROS_VER','CAIXA_VER','TRANSACOES_VER',"
                    + "'DASHBOARD_VER','FECHAMENTO_VER','RECEBIMENTOS_VER') and " + FAMILIA + ")";

    /** As divisões salvas ("Pais 50/50") aparecem no editor de compra. */
    public static final String LER_DIVISOES =
            "hasAnyAuthority('CADASTROS_VER','CAIXA_EDITAR','TRANSACOES_EDITAR') and " + FAMILIA;

    /** Cartões e contas: o cadastro e o filtro da tela Cartão de crédito. */
    public static final String LER_CARTOES = "hasAnyAuthority('CADASTROS_VER','TRANSACOES_VER') and " + FAMILIA;

    /** O estado do mês (publicado ou não) aparece no fechamento e no Cartão de crédito. */
    public static final String LER_FECHAMENTOS = "hasAnyAuthority('FECHAMENTO_VER','TRANSACOES_VER') and " + FAMILIA;
}
