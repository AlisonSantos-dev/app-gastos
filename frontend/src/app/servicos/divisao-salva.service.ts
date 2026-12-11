/*
 * SERVIÇO DAS DIVISÕES SALVAS (os "moldes", como "Pais 50/50" e "Spotify Família").
 * Por enquanto, só a lista, para usar no editor de transações.
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { DivisaoSalva } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class DivisaoSalvaService {
  private readonly http = inject(HttpClient);

  /** GET /api/divisoes-salvas */
  listar(): Observable<DivisaoSalva[]> {
    return this.http.get<DivisaoSalva[]>(`${API_URL}/divisoes-salvas`);
  }
}
