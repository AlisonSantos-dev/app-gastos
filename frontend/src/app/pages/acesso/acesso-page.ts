/*
 * TELA DE ACESSO: uma "moldura" com duas abas, cada uma é uma rota filha.
 *
 *   /acesso/perfis    -> PerfisAcesso   (que permissões cada perfil tem)
 *   /acesso/usuarios  -> UsuariosAcesso (quem entra no app e com qual perfil)
 *
 * Mesmo truque do CadastrosPage: ROTAS ANINHADAS, com o <router-outlet /> aqui dentro.
 * Só entra quem tem a permissão ACESSO_ADMINISTRAR (veja o permissaoGuard no app.routes.ts).
 */
import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-acesso-page',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <h1>Acesso</h1>

    <nav class="abas" aria-label="Acesso">
      <a routerLink="perfis" routerLinkActive="ativa">🛡️ Perfis de acesso</a>
      <a routerLink="usuarios" routerLinkActive="ativa">🔑 Usuários</a>
    </nav>

    <!-- aqui entra a aba escolhida -->
    <router-outlet />
  `,
  styles: `
    .abas {
      display: flex;
      gap: 4px;
      margin: 16px 0 20px;
      border-bottom: 1px solid var(--borda);
      overflow-x: auto;
    }
    .abas a {
      padding: 10px 14px;
      margin-bottom: -1px;
      border-bottom: 2px solid transparent;
      color: var(--texto-suave);
      text-decoration: none;
      white-space: nowrap;
    }
    .abas a.ativa {
      color: var(--primaria);
      border-bottom-color: var(--primaria);
      font-weight: 600;
    }
  `,
})
export class AcessoPage {}
