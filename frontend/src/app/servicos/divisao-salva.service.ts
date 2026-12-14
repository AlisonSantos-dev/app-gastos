/*
 * SERVIÇO DAS DIVISÕES SALVAS (os "moldes", como "Pais 50/50" e "Spotify Família").
 *
 *   GET    /api/divisoes-salvas?incluirInativas=true
 *   POST   /api/divisoes-salvas
 *   PUT    /api/divisoes-salvas/{id}
 *   DELETE /api/divisoes-salvas/{id}   (desativa)
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { DivisaoSalva, PedidoDivisaoSalva } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class DivisaoSalvaService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_URL}/divisoes-salvas`;

  listar(incluirInativas = false): Observable<DivisaoSalva[]> {
    return this.http.get<DivisaoSalva[]>(this.url, { params: new HttpParams().set('incluirInativas', incluirInativas) });
  }

  criar(pedido: PedidoDivisaoSalva): Observable<DivisaoSalva> {
    return this.http.post<DivisaoSalva>(this.url, pedido);
  }

  atualizar(id: number, pedido: PedidoDivisaoSalva): Observable<DivisaoSalva> {
    return this.http.put<DivisaoSalva>(`${this.url}/${id}`, pedido);
  }

  desativar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
