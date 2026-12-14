/*
 * SERVIÇO DE CONTAS FIXAS: espelha o ContaFixaController e o GrupoVisibilidadeController.
 *
 *   GET    /api/contas-fixas?incluirInativas=true
 *   POST   /api/contas-fixas
 *   PUT    /api/contas-fixas/{id}
 *   DELETE /api/contas-fixas/{id}                        (desativa)
 *   GET    /api/contas-fixas/grupos                      quem vê cada grupo
 *   PUT    /api/contas-fixas/grupos/{grupo}/visibilidade
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { ContaFixa, GrupoVisivel, PedidoContaFixa } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class ContaFixaService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_URL}/contas-fixas`;

  listar(incluirInativas = false): Observable<ContaFixa[]> {
    return this.http.get<ContaFixa[]>(this.url, { params: new HttpParams().set('incluirInativas', incluirInativas) });
  }

  criar(pedido: PedidoContaFixa): Observable<ContaFixa> {
    return this.http.post<ContaFixa>(this.url, pedido);
  }

  atualizar(id: number, pedido: PedidoContaFixa): Observable<ContaFixa> {
    return this.http.put<ContaFixa>(`${this.url}/${id}`, pedido);
  }

  desativar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }

  grupos(): Observable<GrupoVisivel[]> {
    return this.http.get<GrupoVisivel[]>(`${this.url}/grupos`);
  }

  /** encodeURIComponent: "Nossa casa" vira "Nossa%20casa" na URL */
  definirVisibilidade(grupo: string, pessoaIds: number[]): Observable<GrupoVisivel> {
    return this.http.put<GrupoVisivel>(`${this.url}/grupos/${encodeURIComponent(grupo)}/visibilidade`, { pessoaIds });
  }
}
