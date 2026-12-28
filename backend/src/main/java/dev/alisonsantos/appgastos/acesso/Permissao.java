package dev.alisonsantos.appgastos.acesso;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * O catálogo de tudo o que um perfil pode permitir.
 *
 * O catálogo vive AQUI, no código (como o enum que ele é): o banco só guarda quais
 * permissões cada perfil tem. Assim, uma permissão nova nasce junto do código que a
 * usa, e não existe permissão "esquecida" no banco que nenhum endpoint confere.
 *
 * Convenção: TELA_VER deixa abrir e consultar a tela; TELA_EDITAR deixa alterar
 * (e exige o VER da mesma tela). As ESPECIAIS não seguem esse par.
 */
public enum Permissao {

    DASHBOARD_VER(Tela.DASHBOARD, Acao.VER, "Ver o dashboard"),

    CAIXA_VER(Tela.CAIXA, Acao.VER, "Ver a caixa de entrada"),
    CAIXA_EDITAR(Tela.CAIXA, Acao.EDITAR, "Definir dono, editar e confirmar compras"),

    TRANSACOES_VER(Tela.TRANSACOES, Acao.VER, "Ver as compras do cartão"),
    TRANSACOES_EDITAR(Tela.TRANSACOES, Acao.EDITAR, "Editar nome, categoria, dono e divisão das compras"),

    CONTA_CORRENTE_VER(Tela.CONTA_CORRENTE, Acao.VER, "Ver o extrato da conta corrente"),

    FECHAMENTO_VER(Tela.FECHAMENTO, Acao.VER, "Ver o fechamento do mês"),
    FECHAMENTO_EDITAR(Tela.FECHAMENTO, Acao.EDITAR, "Publicar e despublicar o mês"),

    RECEBIMENTOS_VER(Tela.RECEBIMENTOS, Acao.VER, "Ver quem pagou e quem deve"),
    RECEBIMENTOS_EDITAR(Tela.RECEBIMENTOS, Acao.EDITAR, "Registrar e remover recebimentos"),

    CONTESTACOES_VER(Tela.CONTESTACOES, Acao.VER, "Ver as contestações dos membros"),
    CONTESTACOES_EDITAR(Tela.CONTESTACOES, Acao.EDITAR, "Responder as contestações"),

    MEUS_MESES_VER(Tela.MEUS_MESES, Acao.VER, "Ver os meses publicados da própria pessoa"),
    MEUS_MESES_EDITAR(Tela.MEUS_MESES, Acao.EDITAR, "Contestar uma compra"),

    CADASTROS_VER(Tela.CADASTROS, Acao.VER, "Ver pessoas, cartões, regras, contas fixas e divisões"),
    CADASTROS_EDITAR(Tela.CADASTROS, Acao.EDITAR,
            "Alterar os cadastros, criar regras, sincronizar com o banco e importar a planilha"),

    ACESSO_ADMINISTRAR(Tela.ACESSO, Acao.ESPECIAL, "Ver e editar perfis de acesso e usuários"),
    DADOS_FAMILIA_VER(Tela.DADOS, Acao.ESPECIAL, "Ver os dados de todas as pessoas (sem isto, só os da própria pessoa)");

    public enum Acao {
        VER("Ver"),
        EDITAR("Editar"),
        ESPECIAL("Permitir");

        private final String rotulo;

        Acao(String rotulo) {
            this.rotulo = rotulo;
        }

        public String getRotulo() {
            return rotulo;
        }
    }

    private final Tela tela;
    private final Acao acao;
    private final String descricao;

    Permissao(Tela tela, Acao acao, String descricao) {
        this.tela = tela;
        this.acao = acao;
        this.descricao = descricao;
    }

    public Tela getTela() {
        return tela;
    }

    public Acao getAcao() {
        return acao;
    }

    public String getDescricao() {
        return descricao;
    }

    /** O VER que esta permissão exige (só o EDITAR exige). */
    public Optional<Permissao> exigida() {
        if (acao != Acao.EDITAR) {
            return Optional.empty();
        }
        return Arrays.stream(values()).filter(p -> p.tela == tela && p.acao == Acao.VER).findFirst();
    }

    public static List<Permissao> daTela(Tela tela) {
        return Arrays.stream(values()).filter(p -> p.tela == tela).toList();
    }
}
