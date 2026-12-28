package dev.alisonsantos.appgastos.acesso;

/**
 * As regras de acesso de cada endpoint, escritas uma vez só e usadas no
 * @PreAuthorize dos controllers (a checagem de verdade fica no BACKEND; o front
 * só esconde menu e rota por conveniência).
 *
 * Cada constante é uma expressão do Spring Security sobre as "authorities" do
 * usuário (as permissões, carregadas do banco a cada requisição).
 *
 * DOIS TIPOS DE TELA:
 *   - Telas "por pessoa" (Caixa, Cartão de crédito, Fechamento, Recebimentos, Contestações):
 *     basta a permissão da tela. Quem não tem DADOS_FAMILIA_VER vê só os dados da própria pessoa;
 *     esse filtro é feito nos services (EscopoPessoa), porque o @PreAuthorize só diz "pode abrir
 *     a tela?", não "quais linhas?".
 *   - Telas "da família" (Cadastros, Conta corrente, Faturas, ações em massa): não existe "a parte
 *     da pessoa", então exigem a permissão da tela E DADOS_FAMILIA_VER.
 */
public final class Autorizacao {

    private Autorizacao() {
    }

    private static final String FAMILIA = "hasAuthority('DADOS_FAMILIA_VER')";

    // ---- telas por pessoa: só a permissão da tela (o service filtra pela pessoa) ----
    public static final String CAIXA_VER = "hasAuthority('CAIXA_VER')";
    public static final String CAIXA_EDITAR = "hasAuthority('CAIXA_EDITAR')";
    public static final String RECEBIMENTOS_VER = "hasAuthority('RECEBIMENTOS_VER')";
    public static final String RECEBIMENTOS_EDITAR = "hasAuthority('RECEBIMENTOS_EDITAR')";
    public static final String CONTESTACOES_VER = "hasAuthority('CONTESTACOES_VER')";
    public static final String CONTESTACOES_EDITAR = "hasAuthority('CONTESTACOES_EDITAR')";

    // ---- da família: a permissão da tela + família ----
    /** Confirmar "tudo até uma data" mexe nas compras de todos. */
    public static final String CAIXA_EM_MASSA = "hasAuthority('CAIXA_EDITAR') and " + FAMILIA;
    /** As faturas (total do cartão, de todos). */
    public static final String FATURAS_VER = "hasAuthority('TRANSACOES_VER') and " + FAMILIA;
    /** Os Pix recebidos na conta corrente, para registrar recebimentos. */
    public static final String RECEBIMENTOS_SUGESTOES = "hasAuthority('RECEBIMENTOS_VER') and " + FAMILIA;
    /** Publicar e reabrir o mês: mexe no fechamento de todos. */
    public static final String FECHAMENTO_EDITAR = "hasAuthority('FECHAMENTO_EDITAR') and " + FAMILIA;
    public static final String CADASTROS_VER = "hasAuthority('CADASTROS_VER') and " + FAMILIA;
    public static final String CADASTROS_EDITAR = "hasAuthority('CADASTROS_EDITAR') and " + FAMILIA;

    // ---- só a permissão (a tela é da própria pessoa) ----
    public static final String DASHBOARD_FAMILIA = "hasAuthority('DASHBOARD_VER') and " + FAMILIA;
    public static final String DASHBOARD_PROPRIO = "hasAuthority('DASHBOARD_VER')";
    public static final String MEUS_MESES_VER = "hasAuthority('MEUS_MESES_VER')";
    public static final String MEUS_MESES_EDITAR = "hasAuthority('MEUS_MESES_EDITAR')";
    public static final String ACESSO = "hasAuthority('ACESSO_ADMINISTRAR')";

    // ---- leituras que mais de uma tela usa (qualquer uma das permissões) ----

    /**
     * A listagem de compras: Caixa e Cartão de crédito (por pessoa) e Conta corrente (da família).
     * Quem não tem DADOS_FAMILIA_VER só recebe as compras de cartão de crédito da própria pessoa.
     */
    public static final String LER_TRANSACOES =
            "hasAnyAuthority('CAIXA_VER','TRANSACOES_VER') or (hasAuthority('CONTA_CORRENTE_VER') and " + FAMILIA + ")";
    /** Editar compra (nome, dono, divisão, salvar único): a Caixa e o Cartão de crédito usam o mesmo editor. */
    public static final String EDITAR_TRANSACOES = "hasAnyAuthority('CAIXA_EDITAR','TRANSACOES_EDITAR')";
    /** A lista de pessoas alimenta filtros e editores de várias telas; o Acesso precisa dela para ligar usuário a pessoa. */
    public static final String LER_PESSOAS =
            "hasAnyAuthority('ACESSO_ADMINISTRAR','CAIXA_VER','TRANSACOES_VER','FECHAMENTO_VER','RECEBIMENTOS_VER',"
                    + "'CONTESTACOES_VER') or (hasAnyAuthority('CADASTROS_VER','DASHBOARD_VER') and " + FAMILIA + ")";
    /** As divisões salvas ("Pais 50/50") aparecem no editor de compra. */
    public static final String LER_DIVISOES =
            "hasAnyAuthority('CAIXA_EDITAR','TRANSACOES_EDITAR') or (hasAuthority('CADASTROS_VER') and " + FAMILIA + ")";
    /**
     * Cartões e contas: o cadastro (da família) e o filtro da tela Cartão de crédito (por pessoa:
     * o service devolve só os cartões ligados à pessoa ou com compras dela).
     */
    public static final String LER_CARTOES =
            "hasAuthority('TRANSACOES_VER') or (hasAuthority('CADASTROS_VER') and " + FAMILIA + ")";
    /** O estado do mês (publicado ou não) aparece no fechamento e no Cartão de crédito; o service filtra pela pessoa. */
    public static final String LER_FECHAMENTOS = "hasAnyAuthority('FECHAMENTO_VER','TRANSACOES_VER')";
}
