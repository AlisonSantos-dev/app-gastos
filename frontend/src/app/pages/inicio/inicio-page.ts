/*
 * A TELA INICIAL (provisória).
 *
 * Por enquanto, ela serve para PROVAR que o login funciona de ponta a ponta:
 * chama GET /api/auth/eu, uma rota que só responde com token válido.
 * Se os seus dados aparecerem, o interceptor colocou o token sozinho. ✅
 *
 * Na Etapa 23, esta tela vira o painel com os resumos do mês.
 */
import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';

import { API_URL } from '../../core/api';
import { AuthService } from '../../core/auth/auth.service';
import { Usuario } from '../../core/auth/auth.models';

@Component({
  selector: 'app-inicio-page',
  imports: [DatePipe], // o "| date" do HTML formata datas
  templateUrl: './inicio-page.html',
  styleUrl: './inicio-page.scss',
})
export class InicioPage {
  protected readonly auth = inject(AuthService);
  private readonly http = inject(HttpClient);

  readonly eu = signal<Usuario | null>(null);
  readonly erro = signal<string | null>(null);

  constructor() {
    // Repare: NÃO colocamos o token aqui. Quem coloca é o interceptor.
    this.http.get<Usuario>(`${API_URL}/auth/eu`).subscribe({
      next: (usuario) => this.eu.set(usuario),
      error: () => this.erro.set('Não consegui buscar seus dados na API.'),
    });
  }
}
