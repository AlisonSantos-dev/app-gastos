/*
 * SERVIÇO DE PESSOAS: por enquanto, só a lista (para escolher o dono na caixa).
 * Na Etapa 26 (cadastros), ele ganha criar, editar e desativar.
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { Pessoa } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class PessoaService {
  private readonly http = inject(HttpClient);

  /** GET /api/pessoas  (só as ativas) */
  listar(): Observable<Pessoa[]> {
    return this.http.get<Pessoa[]>(`${API_URL}/pessoas`);
  }
}
