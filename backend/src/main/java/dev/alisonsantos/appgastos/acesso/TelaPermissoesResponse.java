package dev.alisonsantos.appgastos.acesso;

import java.util.Arrays;
import java.util.List;

/**
 * O catálogo para a tela de perfis: as permissões agrupadas por tela.
 * "acao" é VER, EDITAR ou ESPECIAL (ACESSO_ADMINISTRAR e DADOS_FAMILIA_VER).
 */
public record TelaPermissoesResponse(String chave, String rotulo, List<Item> permissoes) {

    public record Item(String codigo, String acao, String rotulo, String descricao) {
    }

    public static List<TelaPermissoesResponse> catalogo() {
        return Arrays.stream(Tela.values())
                .map(tela -> new TelaPermissoesResponse(tela.name(), tela.getRotulo(),
                        Permissao.daTela(tela).stream()
                                .map(p -> new Item(p.name(), p.getAcao().name(), p.getAcao().getRotulo(), p.getDescricao()))
                                .toList()))
                .toList();
    }
}
