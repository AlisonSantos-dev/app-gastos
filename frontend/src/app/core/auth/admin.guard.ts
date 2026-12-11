/*
 * PORTEIRO DE ADMIN: só deixa abrir a tela se quem está logado for ADMIN.
 * Membro que digitar /caixa na barra de endereço volta para o início.
 *
 * (De novo: é conforto. Quem protege de verdade é o backend, que responde
 *  403 para membro em qualquer /api/... que não seja /api/eu/...)
 */
import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from './auth.service';

export const adminGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.ehAdmin() ? true : inject(Router).createUrlTree(['/inicio']);
};
