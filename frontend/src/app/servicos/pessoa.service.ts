/*
 * SERVIÇO DE PESSOAS: espelha o PessoaController do backend.
 *
 *   GET    /api/pessoas?incluirInativas=true
 *   POST   /api/pessoas
 *   PUT    /api/pessoas/{id}
 *   DELETE /api/pessoas/{id}   (desativa: a pessoa some das listas, mas o histórico fica)
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { PedidoPessoa, Pessoa } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class PessoaService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_URL}/pessoas`;

  /** Por padrão, só as ativas (é o que as outras telas usam) */
  listar(incluirInativas = false): Observable<Pessoa[]> {
    return this.http.get<Pessoa[]>(this.url, { params: new HttpParams().set('incluirInativas', incluirInativas) });
  }

  criar(pedido: PedidoPessoa): Observable<Pessoa> {
    return this.http.post<Pessoa>(this.url, pedido);
  }

  atualizar(id: number, pedido: PedidoPessoa): Observable<Pessoa> {
    return this.http.put<Pessoa>(`${this.url}/${id}`, pedido);
  }

  desativar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
