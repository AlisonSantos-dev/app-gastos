/*
 * PORTEIRO DE PERMISSÃO: só deixa abrir a tela se o perfil de quem está logado
 * tiver QUALQUER uma das permissões pedidas.
 *
 * É uma "fábrica": permissaoGuard('CAIXA_VER') devolve o porteiro daquela rota.
 * Quem não pode volta para o início.
 *
 * (De novo: é conforto. Quem protege de verdade é o backend, que responde 403
 *  em qualquer /api/... sem a permissão da tela.)
 */
import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from './auth.service';

export function permissaoGuard(...permissoes: string[]): CanActivateFn {
  return () => {
    const auth = inject(AuthService);
    return auth.pode(...permissoes) ? true : inject(Router).createUrlTree(['/inicio']);
  };
}

/**
 * O mesmo porteiro, mas para telas "da família" (Conta corrente, Cadastros): além da permissão
 * da tela, exige DADOS_FAMILIA_VER, porque não existe "a parte da pessoa" nesses dados.
 */
export function permissaoDaFamiliaGuard(...permissoes: string[]): CanActivateFn {
  return () => {
    const auth = inject(AuthService);
    return auth.pode(...permissoes) && auth.veFamilia() ? true : inject(Router).createUrlTree(['/inicio']);
  };
}
