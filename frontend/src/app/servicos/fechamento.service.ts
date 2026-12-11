/*
 * SERVIÇO DE FECHAMENTO: por enquanto, só a consulta do resumo do mês
 * (usada na tela inicial). Na Etapa 25, ele ganha itens, publicar e reabrir.
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { Fechamento } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class FechamentoService {
  private readonly http = inject(HttpClient);

  /** GET /api/fechamentos/2026-12  (a prévia, ou o publicado se já fechou) */
  consultar(competencia: string): Observable<Fechamento> {
    return this.http.get<Fechamento>(`${API_URL}/fechamentos/${competencia}`);
  }
}
