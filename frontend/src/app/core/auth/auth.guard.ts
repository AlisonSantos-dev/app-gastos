/*
 * O GUARD: o "porteiro" das rotas.
 * Antes de abrir uma tela protegida, o Angular pergunta a ele: "pode entrar?"
 *
 *   - Logado: true, a tela abre.
 *   - Não logado: manda para /login, guardando para onde a pessoa queria ir
 *     (?voltar=/caixa), para voltar lá depois de entrar.
 *
 * IMPORTANTE: isso é conforto, não segurança. Quem protege os dados de verdade
 * é o backend (Spring Security), que recusa qualquer chamada sem token válido.
 */
import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from './auth.service';

export const authGuard: CanActivateFn = (_rota, estado) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  if (auth.token()) {
    return true;
  }
  return router.createUrlTree(['/login'], { queryParams: { voltar: estado.url } });
};
