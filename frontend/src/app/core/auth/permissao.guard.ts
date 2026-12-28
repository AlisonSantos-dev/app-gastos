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
