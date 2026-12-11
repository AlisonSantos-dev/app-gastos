/*
 * O INTERCEPTOR: um "filtro" por onde passa TODA chamada HTTP do app.
 * É parecido com um Filter do Spring, só que do lado do front.
 *
 * Ele faz duas coisas:
 *   1. Na ida: coloca o cabeçalho "Authorization: Bearer <token>" (como a aba
 *      Authorization do Postman), para você não precisar lembrar em cada tela.
 *   2. Na volta: se a API responder 401 (token vencido ou inválido), apaga a
 *      sessão e manda para a tela de login.
 */
import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';

import { API_URL } from '../api';
import { AuthService } from './auth.service';

export const authInterceptor: HttpInterceptorFn = (requisicao, proximo) => {
  const auth = inject(AuthService);

  // Só mexe nas chamadas para a NOSSA API (nunca manda o token para outro site)
  if (!requisicao.url.startsWith(API_URL)) {
    return proximo(requisicao);
  }

  const ehLogin = requisicao.url.endsWith('/auth/login');
  const token = auth.token();

  // Requisições são imutáveis: "clone" cria uma cópia com o cabeçalho a mais
  const comToken =
    token && !ehLogin
      ? requisicao.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : requisicao;

  return proximo(comToken).pipe(
    catchError((erro: HttpErrorResponse) => {
      // 401 fora do login = sessão vencida. (No login, 401 é "senha errada": a tela trata.)
      if (erro.status === 401 && !ehLogin) {
        auth.sessaoExpirada();
      }
      // Repassa o erro para quem fez a chamada poder mostrar uma mensagem
      return throwError(() => erro);
    }),
  );
};
