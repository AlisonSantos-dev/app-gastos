/*
 * SERVIÇO DE CARTÕES E CONTAS.
 *
 * Cartões e contas não são criados aqui: eles chegam pela sincronização
 * com a Pluggy. Aqui você só CONFIGURA (apelido, cor, dono...).
 *
 *   GET /api/contas        as contas, cada uma com os seus cartões
 *   PUT /api/contas/{id}   banco, nome, dono padrão, ativa
 *   GET /api/cartoes       os cartões, com dono padrão e candidatos
 *   PUT /api/cartoes/{id}  apelido, tipo, cor, modo do dono, dono padrão, candidatos
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { Cartao, Conta, PedidoCartao, PedidoConta } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class CartaoService {
  private readonly http = inject(HttpClient);

  listarContas(): Observable<Conta[]> {
    return this.http.get<Conta[]>(`${API_URL}/contas`);
  }

  atualizarConta(id: number, pedido: PedidoConta): Observable<Conta> {
    return this.http.put<Conta>(`${API_URL}/contas/${id}`, pedido);
  }

  listarCartoes(): Observable<Cartao[]> {
    return this.http.get<Cartao[]>(`${API_URL}/cartoes`);
  }

  configurarCartao(id: number, pedido: PedidoCartao): Observable<Cartao> {
    return this.http.put<Cartao>(`${API_URL}/cartoes/${id}`, pedido);
  }
}
