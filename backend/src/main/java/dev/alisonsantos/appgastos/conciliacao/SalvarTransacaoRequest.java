package dev.alisonsantos.appgastos.conciliacao;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/**
 * O "Salvar" único do editor: tudo o que mudou, numa requisição só.
 *
 * Todos os campos são opcionais: só o que vier preenchido é alterado.
 *   descricao   o nome da compra (null = não mexe)
 *   categoria   a categoria (null = não mexe; texto vazio = volta para a automática)
 *   observacao  a observação (null = não mexe; texto vazio apaga)
 *   destino     um dono ou uma divisão (null = não mexe)
 *   confirmar   além de salvar, marca a compra como revisada (como o "Confirmar" da caixa)
 *
 * @param propagarParcelas vale para todas as parcelas da compra (padrão: sim)
 */
public record SalvarTransacaoRequest(

        @Size(max = 255, message = "deve ter no máximo 255 caracteres")
        String descricao,

        @Size(max = 60, message = "deve ter no máximo 60 caracteres")
        String categoria,

        @Size(max = 500, message = "deve ter no máximo 500 caracteres")
        String observacao,

        Boolean contaNosGastos,

        @Valid
        DestinoRequest destino,

        Boolean propagarParcelas,

        boolean confirmar
) {

    boolean devePropagar() {
        return !Boolean.FALSE.equals(propagarParcelas);
    }
}
