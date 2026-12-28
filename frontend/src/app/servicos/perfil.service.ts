/*
 * SERVIÇO DE PERFIS DE ACESSO: espelha o PerfilController e o catálogo de permissões.
 *
 *   GET    /api/permissoes       o catálogo: as permissões agrupadas por tela
 *   GET    /api/perfis           a tabela (nome, qtd. de permissões, qtd. de usuários)
 *   GET    /api/perfis/{id}      um perfil com a lista de permissões
 *   POST   /api/perfis           criar
 *   PUT    /api/perfis/{id}      editar (nome + permissões)
 *   DELETE /api/perfis/{id}      excluir (422 se tiver usuários ou for o último administrador)
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { GrupoPermissoes, PedidoPerfil, Perfil, PerfilResumo } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class PerfilService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_URL}/perfis`;

  catalogo(): Observable<GrupoPermissoes[]> {
    return this.http.get<GrupoPermissoes[]>(`${API_URL}/permissoes`);
  }

  listar(): Observable<PerfilResumo[]> {
    return this.http.get<PerfilResumo[]>(this.url);
  }

  buscar(id: number): Observable<Perfil> {
    return this.http.get<Perfil>(`${this.url}/${id}`);
  }

  criar(pedido: PedidoPerfil): Observable<Perfil> {
    return this.http.post<Perfil>(this.url, pedido);
  }

  atualizar(id: number, pedido: PedidoPerfil): Observable<Perfil> {
    return this.http.put<Perfil>(`${this.url}/${id}`, pedido);
  }

  excluir(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
