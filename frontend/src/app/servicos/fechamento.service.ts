/*
 * SERVIÇO DE FECHAMENTO: espelha o FechamentoController do backend.
 *
 *   GET    /api/fechamentos/{competencia}               o resumo do mês
 *   GET    /api/fechamentos/{competencia}/itens          as linhas de uma pessoa
 *   POST   /api/fechamentos/{competencia}/publicar       congela o mês
 *   DELETE /api/fechamentos/{competencia}/publicacao     reabre o mês
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { Fechamento, ItemFechamento } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class FechamentoService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_URL}/fechamentos`;

  /** O resumo do mês (a prévia, ou a foto congelada se já foi publicado) */
  consultar(competencia: string): Observable<Fechamento> {
    return this.http.get<Fechamento>(`${this.url}/${competencia}`);
  }

  /** As linhas de uma pessoa (ou as sem dono, com semDono = true) */
  itens(competencia: string, pessoaId: number | null, semDono = false): Observable<ItemFechamento[]> {
    let params = new HttpParams().set('semDono', semDono);
    if (pessoaId !== null) {
      params = params.set('pessoaId', pessoaId);
    }
    return this.http.get<ItemFechamento[]>(`${this.url}/${competencia}/itens`, { params });
  }

  /** Publica o mês. Com pendências, só publica com forcar = true. */
  publicar(competencia: string, forcar = false): Observable<Fechamento> {
    const params = new HttpParams().set('forcar', forcar);
    return this.http.post<Fechamento>(`${this.url}/${competencia}/publicar`, null, { params });
  }

  /** Reabre um mês publicado (volta a ser prévia) */
  reabrir(competencia: string): Observable<void> {
    return this.http.delete<void>(`${this.url}/${competencia}/publicacao`);
  }
}
