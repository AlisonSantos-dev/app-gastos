/*
 * SERVIÇO DE RECEBIMENTOS: espelha o RecebimentoController do backend.
 *
 *   GET    /api/recebimentos/competencias/{competencia}   quem pagou e quem deve
 *   GET    /api/recebimentos/sugestoes                    Pix que parecem pagamentos
 *   POST   /api/recebimentos                              registrar um pagamento
 *   DELETE /api/recebimentos/{id}                         apagar um registro errado
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { PainelRecebimentos, PedidoRecebimento, Recebimento, SugestaoRecebimento } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class RecebimentoService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_URL}/recebimentos`;

  painel(competencia: string): Observable<PainelRecebimentos> {
    return this.http.get<PainelRecebimentos>(`${this.url}/competencias/${competencia}`);
  }

  sugestoes(dias = 60): Observable<SugestaoRecebimento[]> {
    return this.http.get<SugestaoRecebimento[]>(`${this.url}/sugestoes`, {
      params: new HttpParams().set('dias', dias),
    });
  }

  registrar(pedido: PedidoRecebimento): Observable<Recebimento> {
    return this.http.post<Recebimento>(this.url, pedido);
  }

  remover(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
