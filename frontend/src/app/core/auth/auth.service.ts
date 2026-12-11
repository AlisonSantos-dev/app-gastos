/*
 * O SERVIÇO DE LOGIN: faz o login, guarda o token e sabe quem está logado.
 *
 * É o equivalente a um @Service do Spring.
 * "providedIn: 'root'" quer dizer: existe UMA instância só, para o app todo
 * (igual a um bean singleton do Spring).
 *
 * ONDE O TOKEN FICA: no "localStorage" do navegador, um pequeno armazenamento
 * que sobrevive quando você fecha a aba. Assim você não precisa logar de novo
 * toda hora. Ao sair (ou quando o token vence), apagamos.
 */
import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';

import { API_URL } from '../api';
import { LoginRequest, LoginResponse, Usuario } from './auth.models';

const CHAVE_SESSAO = 'app-gastos.sessao';

/** O que guardamos no navegador */
interface Sessao {
  token: string;
  expiraEm: string;
  usuario: Usuario;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  // inject() pede uma dependência pronta, como o @Autowired
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  // signal = variável "viva": quem usa (a tela, o menu) se atualiza sozinho quando ela muda
  private readonly sessao = signal<Sessao | null>(this.lerSessaoGuardada());

  // computed = valor CALCULADO a partir de outros signals (recalcula sozinho)
  readonly usuario = computed(() => this.sessao()?.usuario ?? null);
  readonly estaLogado = computed(() => this.sessao() !== null);
  readonly ehAdmin = computed(() => this.usuario()?.perfil === 'ADMIN');
  readonly nome = computed(() => this.usuario()?.pessoa ?? this.usuario()?.email ?? '');

  /** O token atual, ou null se não estiver logado (o interceptor usa isso) */
  token(): string | null {
    const atual = this.sessao();
    if (!atual) {
      return null;
    }
    // Se venceu, faz de conta que não está logado
    if (new Date(atual.expiraEm).getTime() <= Date.now()) {
      this.limpar();
      return null;
    }
    return atual.token;
  }

  /**
   * Faz o login. Devolve um Observable: uma "promessa de resposta" que chega depois.
   * Quem chama usa .subscribe(...) para receber o resultado (ou o erro).
   */
  login(dados: LoginRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${API_URL}/auth/login`, dados).pipe(
      // tap = "quando a resposta chegar, faça isto também" (sem alterar a resposta)
      tap((resposta) => {
        const nova: Sessao = {
          token: resposta.token,
          expiraEm: resposta.expiraEm,
          usuario: resposta.usuario,
        };
        this.sessao.set(nova);
        this.guardar(nova);
      }),
    );
  }

  /** Sai: apaga a sessão e volta para o login */
  sair(): void {
    this.limpar();
    this.router.navigate(['/login']);
  }

  /** Usado quando a API responde 401 (token vencido ou inválido) */
  sessaoExpirada(): void {
    this.limpar();
    this.router.navigate(['/login'], { queryParams: { expirou: 1 } });
  }

  // ---------- guardar e ler do navegador ----------

  private limpar(): void {
    this.sessao.set(null);
    try {
      localStorage.removeItem(CHAVE_SESSAO);
    } catch {
      // navegador sem armazenamento (ex.: janela anônima restrita): só ignora
    }
  }

  private guardar(sessao: Sessao): void {
    try {
      localStorage.setItem(CHAVE_SESSAO, JSON.stringify(sessao));
    } catch {
      // sem armazenamento: o login vale só enquanto a aba estiver aberta
    }
  }

  private lerSessaoGuardada(): Sessao | null {
    try {
      const texto = localStorage.getItem(CHAVE_SESSAO);
      if (!texto) {
        return null;
      }
      const sessao = JSON.parse(texto) as Sessao;
      // Token vencido não serve: descarta
      if (new Date(sessao.expiraEm).getTime() <= Date.now()) {
        localStorage.removeItem(CHAVE_SESSAO);
        return null;
      }
      return sessao;
    } catch {
      return null;
    }
  }
}
