package dev.alisonsantos.appgastos.acesso;

/** Uma linha da tabela de perfis. */
public record PerfilResumoResponse(Long id, String nome, int qtdPermissoes, long qtdUsuarios) {
}
