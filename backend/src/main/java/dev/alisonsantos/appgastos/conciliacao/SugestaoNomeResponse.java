package dev.alisonsantos.appgastos.conciliacao;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Um atalho do "Já usados antes": um nome que você já deu à mão a compras com a
 * mesma descrição do banco, com a categoria e o destino que elas tiveram.
 *
 * @param usos      em quantas compras esse nome + destino foi usado
 * @param ultimaVez a data da compra mais recente que usou
 * @param destino   null se essas compras ficaram sem dono
 */
public record SugestaoNomeResponse(
        String nome,
        String categoria,
        int usos,
        Instant ultimaVez,
        Destino destino
) {

    /** tipo = DONO (pessoaId e pessoaNome) ou DIVISAO (partes, sempre em percentual). */
    public record Destino(String tipo, Long pessoaId, String pessoaNome, List<Parte> partes) {
    }

    public record Parte(Long pessoaId, String nome, BigDecimal percentual) {
    }
}
