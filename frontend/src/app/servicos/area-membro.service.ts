/*
 * SERVIÇO DA ÁREA DO MEMBRO: tudo o que fica em /api/eu/...
 *
 * O backend descobre QUEM é a pessoa pelo token (não existe "pessoaId" na URL).
 * Assim, a Gabi nunca consegue pedir os dados da sua mãe, nem mexendo na URL.
 * Ele também só devolve meses PUBLICADOS: a prévia é só sua.
 *
 *   GET  /api/eu/meses                    os meses publicados da pessoa
 *   GET  /api/eu/meses/{competencia}      o detalhe de um mês
 *   GET  /api/eu/contas-fixas/{competencia}  as contas das casas que ela pode ver
 *   GET  /api/eu/contestacoes             as contestações que ela fez
 *   POST /api/eu/contestacoes             "essa compra não é minha"
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { ContaFixaMes, Contestacao, DetalheMesMembro, MesDoMembro } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class AreaMembroService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_URL}/eu`;

  meses(): Observable<MesDoMembro[]> {
    return this.http.get<MesDoMembro[]>(`${this.url}/meses`);
  }

  mes(competencia: string): Observable<DetalheMesMembro> {
    return this.http.get<DetalheMesMembro>(`${this.url}/meses/${competencia}`);
  }

  contasFixas(competencia: string): Observable<ContaFixaMes[]> {
    return this.http.get<ContaFixaMes[]>(`${this.url}/contas-fixas/${competencia}`);
  }

  minhasContestacoes(): Observable<Contestacao[]> {
    return this.http.get<Contestacao[]>(`${this.url}/contestacoes`);
  }

  contestar(transacaoId: number, motivo: string | null): Observable<Contestacao> {
    return this.http.post<Contestacao>(`${this.url}/contestacoes`, { transacaoId, motivo });
  }
}
