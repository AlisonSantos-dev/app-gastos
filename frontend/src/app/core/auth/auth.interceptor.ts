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

/** As rotas da API que funcionam sem login (além do próprio login) */
const ROTAS_ABERTAS = ['/auth/esqueci-senha', '/auth/link-senha', '/auth/definir-senha'];

export const authInterceptor: HttpInterceptorFn = (requisicao, proximo) => {
  const auth = inject(AuthService);

  // Só mexe nas chamadas para a NOSSA API (nunca manda o token para outro site)
  if (!requisicao.url.startsWith(API_URL)) {
    return proximo(requisicao);
  }

  const ehLogin = requisicao.url.endsWith('/auth/login');
  // As rotas abertas (sem login) nunca levam token: um token velho guardado
  // no navegador faria a API recusar com 401 até essas telas
  const ehAberta = ROTAS_ABERTAS.some((rota) => requisicao.url.includes(rota));
  const token = auth.token();

  // Requisições são imutáveis: "clone" cria uma cópia com o cabeçalho a mais
  const comToken =
    token && !ehLogin && !ehAberta
      ? requisicao.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : requisicao;

  return proximo(comToken).pipe(
    catchError((erro: HttpErrorResponse) => {
      // 401 fora do login = sessão vencida. (No login, 401 é "senha errada": a tela trata.)
      if (erro.status === 401 && !ehLogin && !ehAberta) {
        auth.sessaoExpirada();
      }
      // Repassa o erro para quem fez a chamada poder mostrar uma mensagem
      return throwError(() => erro);
    }),
  );
};
