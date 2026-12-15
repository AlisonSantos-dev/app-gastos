/*
 * O DASHBOARD: os números do mês, a linha do tempo e as parcelas.
 *
 *   doAdmin("2027-01")       todo mundo, ao vivo (inclusive a fatura aberta)
 *   doAdmin("2027-01", 3)    só a parte da pessoa 3
 *   doMembro("2026-12")      a área do membro: só a parte dele, dos meses publicados
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { Dashboard } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly http = inject(HttpClient);

  doAdmin(competencia: string, pessoaId?: number | null): Observable<Dashboard> {
    let params = new HttpParams();
    if (pessoaId != null) {
      params = params.set('pessoaId', pessoaId);
    }
    return this.http.get<Dashboard>(`${API_URL}/dashboard/${competencia}`, { params });
  }

  doMembro(competencia: string): Observable<Dashboard> {
    return this.http.get<Dashboard>(`${API_URL}/eu/dashboard/${competencia}`);
  }
}
