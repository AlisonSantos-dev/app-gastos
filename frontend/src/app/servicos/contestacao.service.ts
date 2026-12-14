/*
 * SERVIÇO DE CONTESTAÇÕES (lado do administrador).
 *
 *   GET  /api/contestacoes?status=ABERTA
 *   POST /api/contestacoes/{id}/resolver   { aceita: true/false, resposta }
 *
 * Importante: ACEITAR não muda o mês publicado sozinho. Você corrige o dono
 * da compra em Transações, reabre o mês no Fechamento e publica de novo.
 * Assim, a "foto" do mês nunca muda sem você ver.
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { Contestacao, StatusContestacao } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class ContestacaoService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_URL}/contestacoes`;

  listar(status: StatusContestacao = 'ABERTA'): Observable<Contestacao[]> {
    return this.http.get<Contestacao[]>(this.url, { params: new HttpParams().set('status', status) });
  }

  resolver(id: number, aceita: boolean, resposta: string | null): Observable<Contestacao> {
    return this.http.post<Contestacao>(`${this.url}/${id}/resolver`, { aceita, resposta });
  }
}
