/*
 * SERVIÇO DE REGRAS: por enquanto, só criar (a partir de uma transação).
 * Na Etapa 26 (cadastros), ele ganha listar, editar e desativar.
 *
 * Lembrete: ao criar uma regra, o backend já aplica ela nas compras
 * existentes. O campo "usos" da resposta diz em quantas aplicou.
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { PedidoRegra, Regra } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class RegraService {
  private readonly http = inject(HttpClient);

  /** POST /api/regras */
  criar(pedido: PedidoRegra): Observable<Regra> {
    return this.http.post<Regra>(`${API_URL}/regras`, pedido);
  }
}
