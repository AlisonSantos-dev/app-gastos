/*
 * SERVIÇO DE TRANSAÇÕES: listar, editar e dividir.
 *
 * Espelha três controllers do backend:
 *   TransacaoController        GET    /api/transacoes
 *   EdicaoTransacaoController  PATCH  /api/transacoes/{id}
 *   SalvarESugerirController   POST   /api/transacoes/{id}/salvar
 *                              GET    /api/transacoes/{id}/sugestoes
 *   DivisaoController          PUT    /api/transacoes/{id}/divisao
 *                              DELETE /api/transacoes/{id}/divisao
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import {
  EdicaoTransacao,
  FiltroTransacoes,
  Pagina,
  PedidoDivisao,
  PedidoSalvar,
  ResultadoEdicao,
  ResultadoSalvar,
  SugestaoNome,
  Transacao,
} from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class TransacaoService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_URL}/transacoes`;

  /** GET /api/transacoes?texto=...&de=...&ate=...&cartao=...&somenteGastos=true&pagina=0 */
  listar(filtro: FiltroTransacoes, pagina: number, tamanho = 50): Observable<Pagina<Transacao>> {
    let params = new HttpParams().set('pagina', pagina).set('tamanho', tamanho);
    // Só manda os filtros preenchidos (campo vazio = sem filtro)
    if (filtro.texto?.trim()) params = params.set('texto', filtro.texto.trim());
    if (filtro.de) params = params.set('de', filtro.de);
    if (filtro.ate) params = params.set('ate', filtro.ate);
    if (filtro.cartao?.trim()) params = params.set('cartao', filtro.cartao.trim());
    if (filtro.somenteGastos) params = params.set('somenteGastos', true);
    if (filtro.pessoaId) params = params.set('pessoaId', filtro.pessoaId);
    if (filtro.contaId) params = params.set('contaId', filtro.contaId);
    if (filtro.tipoConta) params = params.set('tipoConta', filtro.tipoConta);
    if (filtro.competencia) params = params.set('competencia', filtro.competencia);
    if (filtro.categoria) params = params.set('categoria', filtro.categoria);
    if (filtro.semCategoria) params = params.set('semCategoria', true);
    return this.http.get<Pagina<Transacao>>(this.url, { params });
  }

  /** PATCH /api/transacoes/{id}: muda só os campos enviados */
  /** Uma transação só, pelo id (o editor da Caixa) */
  buscar(id: number): Observable<Transacao> {
    return this.http.get<Transacao>(`${this.url}/${id}`);
  }

  editar(id: number, pedido: EdicaoTransacao): Observable<ResultadoEdicao> {
    return this.http.patch<ResultadoEdicao>(`${this.url}/${id}`, pedido);
  }

  /** POST /api/transacoes/{id}/salvar: nome, categoria, destino e confirmar, numa transação só */
  salvar(id: number, pedido: PedidoSalvar): Observable<ResultadoSalvar> {
    return this.http.post<ResultadoSalvar>(`${this.url}/${id}/salvar`, pedido);
  }

  /** GET /api/transacoes/{id}/sugestoes: os nomes "já usados antes" para esta descrição do banco */
  sugestoes(id: number): Observable<SugestaoNome[]> {
    return this.http.get<SugestaoNome[]>(`${this.url}/${id}/sugestoes`);
  }

  /** PUT /api/transacoes/{id}/divisao */
  dividir(id: number, pedido: PedidoDivisao): Observable<ResultadoEdicao> {
    return this.http.put<ResultadoEdicao>(`${this.url}/${id}/divisao`, pedido);
  }

  /** POST /api/caixa/{id}/voltar: desfaz o Confirmar (vale para todas as parcelas da compra) */
  voltarParaCaixa(id: number): Observable<ResultadoEdicao> {
    return this.http.post<ResultadoEdicao>(`${API_URL}/caixa/${id}/voltar`, null);
  }

  /** DELETE /api/transacoes/{id}/divisao */
  desfazerDivisao(id: number, propagarParcelas: boolean): Observable<ResultadoEdicao> {
    const params = new HttpParams().set('propagarParcelas', propagarParcelas);
    return this.http.delete<ResultadoEdicao>(`${this.url}/${id}/divisao`, { params });
  }
}
