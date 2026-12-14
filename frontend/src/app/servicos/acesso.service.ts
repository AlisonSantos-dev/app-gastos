/*
 * SERVIÇO DE ACESSO SEM LOGIN: "esqueci minha senha" e o link do e-mail.
 *
 *   POST /api/auth/esqueci-senha   manda o e-mail com o link (resposta sempre igual)
 *   GET  /api/auth/link-senha      confere o link antes de mostrar o formulário
 *   POST /api/auth/definir-senha   cria a senha nova com o link
 *
 * Essas três rotas são abertas no backend (quem usa ainda não entrou).
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { InfoLinkSenha } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class AcessoService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_URL}/auth`;

  esqueciSenha(email: string): Observable<void> {
    return this.http.post<void>(`${this.url}/esqueci-senha`, { email });
  }

  consultarLink(codigo: string): Observable<InfoLinkSenha> {
    return this.http.get<InfoLinkSenha>(`${this.url}/link-senha`, { params: new HttpParams().set('codigo', codigo) });
  }

  definirSenha(codigo: string, novaSenha: string): Observable<void> {
    return this.http.post<void>(`${this.url}/definir-senha`, { codigo, novaSenha });
  }
}
