/*
 * SERVIÇO DE REGRAS: espelha o RegraController do backend.
 *
 * Lembrete: criar, editar ou desativar uma regra REAPLICA a legenda
 * nas compras existentes. O campo "usos" diz em quantas a regra vale.
 *
 *   GET    /api/regras?incluirInativas=true
 *   POST   /api/regras
 *   PUT    /api/regras/{id}
 *   DELETE /api/regras/{id}   (desativa)
 *   POST   /api/regras/{id}/reativar
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { PedidoRegra, Regra, RegraDetalhe } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class RegraService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_URL}/regras`;

  listar(incluirInativas = false): Observable<RegraDetalhe[]> {
    return this.http.get<RegraDetalhe[]>(this.url, { params: new HttpParams().set('incluirInativas', incluirInativas) });
  }

  criar(pedido: PedidoRegra): Observable<Regra> {
    return this.http.post<Regra>(this.url, pedido);
  }

  atualizar(id: number, pedido: PedidoRegra): Observable<RegraDetalhe> {
    return this.http.put<RegraDetalhe>(`${this.url}/${id}`, pedido);
  }

  desativar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }

  reativar(id: number): Observable<RegraDetalhe> {
    return this.http.post<RegraDetalhe>(`${this.url}/${id}/reativar`, null);
  }
}
