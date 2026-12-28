/*
 * SERVIÇO DE USUÁRIOS (os logins do app): espelha o UsuarioController.
 *
 *   GET    /api/usuarios
 *   POST   /api/usuarios                 criar um login
 *   DELETE /api/usuarios/{id}            desativar (você não consegue desativar a si mesmo)
 *   POST   /api/usuarios/{id}/reativar
 *   POST   /api/usuarios/{id}/senha      definir uma senha nova
 *   POST   /api/usuarios/{id}/convite    mandar o e-mail para a pessoa criar a senha
 *   PUT    /api/usuarios/{id}/email      trocar o e-mail (o login) de alguém
 *   PUT    /api/usuarios/{id}/perfil     trocar o perfil de acesso de alguém
 */
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { API_URL } from '../core/api';
import { Usuario } from '../core/auth/auth.models';
import { ConviteResposta, PedidoUsuario } from '../shared/modelos';

@Injectable({ providedIn: 'root' })
export class UsuarioService {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_URL}/usuarios`;

  listar(): Observable<Usuario[]> {
    return this.http.get<Usuario[]>(this.url);
  }

  criar(pedido: PedidoUsuario): Observable<Usuario> {
    return this.http.post<Usuario>(this.url, pedido);
  }

  desativar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }

  reativar(id: number): Observable<void> {
    return this.http.post<void>(`${this.url}/${id}/reativar`, null);
  }

  redefinirSenha(id: number, novaSenha: string): Observable<void> {
    return this.http.post<void>(`${this.url}/${id}/senha`, { novaSenha });
  }

  convidar(id: number): Observable<ConviteResposta> {
    return this.http.post<ConviteResposta>(`${this.url}/${id}/convite`, null);
  }

  /** Troca o perfil de acesso do usuário (as permissões valem na hora, sem novo login) */
  trocarPerfil(id: number, perfilId: number): Observable<Usuario> {
    return this.http.put<Usuario>(`${this.url}/${id}/perfil`, { perfilId });
  }

  alterarEmail(id: number, email: string): Observable<Usuario> {
    return this.http.put<Usuario>(`${this.url}/${id}/email`, { email });
  }
}
