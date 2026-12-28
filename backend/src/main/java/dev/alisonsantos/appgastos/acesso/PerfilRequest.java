package dev.alisonsantos.appgastos.acesso;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Criar ou editar um perfil: o nome e a lista COMPLETA de permissões
 * (os nomes do enum Permissao, ex.: "CAIXA_VER").
 */
public record PerfilRequest(

        @NotBlank(message = "é obrigatório")
        @Size(max = 60, message = "deve ter no máximo 60 caracteres")
        String nome,

        @NotNull(message = "é obrigatório")
        List<String> permissoes
) {
}
