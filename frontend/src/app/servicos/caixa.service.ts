/*
 * SERVIÇO DA CAIXA: todas as chamadas para /api/caixa.
 *
 * Compare com o seu CaixaController do Spring: cada método daqui chama
 * exatamente um endpoint de lá. A tela nunca chama a API direto, sempre
 * passa por aqui (assim, se a URL mudar, você muda num lugar só).
 *
 * Os métodos devolvem Observable: a "promessa de resposta". Quem chama
 * faz .subscribe(...) para receber o resultado.
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { ItemCaixa, MotivoPendencia, Pagina, ResultadoConfirmacao, ResumoCaixa } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class CaixaService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_URL}/caixa`;

  /** GET /api/caixa?motivo=SEM_DONO&pagina=0&tamanho=50 */
  listar(motivo: MotivoPendencia | null, pagina: number, tamanho = 50): Observable<Pagina<ItemCaixa>> {
    // HttpParams monta o "?motivo=...&pagina=..." da URL
    let params = new HttpParams().set('pagina', pagina).set('tamanho', tamanho);
    if (motivo) {
      params = params.set('motivo', motivo);
    }
    return this.http.get<Pagina<ItemCaixa>>(this.url, { params });
  }

  /** GET /api/caixa/resumo */
  resumo(): Observable<ResumoCaixa> {
    return this.http.get<ResumoCaixa>(`${this.url}/resumo`);
  }

  /** POST /api/caixa/{id}/dono  (vale para todas as parcelas da compra) */
  definirDono(id: number, pessoaId: number): Observable<ResultadoConfirmacao> {
    return this.http.post<ResultadoConfirmacao>(`${this.url}/${id}/dono`, { pessoaId });
  }

  /** POST /api/caixa/confirmar  (uma ou várias de uma vez) */
  confirmar(ids: number[]): Observable<ResultadoConfirmacao> {
    return this.http.post<ResultadoConfirmacao>(`${this.url}/confirmar`, { ids });
  }

  /** POST /api/caixa/confirmar-ate  (data no formato "2026-10-30") */
  confirmarAte(data: string): Observable<ResultadoConfirmacao> {
    return this.http.post<ResultadoConfirmacao>(`${this.url}/confirmar-ate`, { data });
  }
}
