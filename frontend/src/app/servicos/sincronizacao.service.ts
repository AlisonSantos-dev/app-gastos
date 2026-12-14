/*
 * SERVIÇO DE SINCRONIZAÇÃO: o "Sincronizar agora".
 *
 *   POST /api/sync          busca na Pluggy as contas, faturas e transações novas,
 *                           aplica as regras e concilia as contas fixas.
 *   GET  /api/sync/ultima   a última sincronização (inclusive a automática),
 *                           os avisos dos bancos e quando roda a próxima.
 *
 * Pode levar de alguns segundos a mais de um minuto (depende dos bancos).
 * Se já tiver um sync rodando, a API responde 409 (conflito).
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { ResumoSync, UltimaSync } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class SincronizacaoService {
  private readonly http = inject(HttpClient);

  sincronizar(): Observable<ResumoSync> {
    return this.http.post<ResumoSync>(`${API_URL}/sync`, null);
  }

  ultima(): Observable<UltimaSync> {
    return this.http.get<UltimaSync>(`${API_URL}/sync/ultima`);
  }
}
