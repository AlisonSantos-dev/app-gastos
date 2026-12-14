/*
 * TELA DE CADASTROS: uma "moldura" com abas, e cada aba é uma rota filha.
 *
 *   /cadastros/pessoas   -> PessoasCadastro
 *   /cadastros/cartoes   -> CartoesCadastro
 *   /cadastros/regras    -> RegrasCadastro
 *   /cadastros/contas-fixas, /divisoes, /usuarios (Etapa 27)
 *
 * Novidade: ROTAS ANINHADAS. Esta tela tem o seu próprio <router-outlet />,
 * e o Angular coloca ali a aba escolhida (veja "children" no app.routes.ts).
 * É o mesmo truque do Shell, só que um nível abaixo.
 */
import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-cadastros-page',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <h1>Cadastros</h1>

    <nav class="abas" aria-label="Cadastros">
      <a routerLink="pessoas" routerLinkActive="ativa">👥 Pessoas</a>
      <a routerLink="cartoes" routerLinkActive="ativa">💳 Cartões e contas</a>
      <a routerLink="regras" routerLinkActive="ativa">🏷️ Regras</a>
      <a routerLink="contas-fixas" routerLinkActive="ativa">🧾 Contas fixas</a>
      <a routerLink="divisoes" routerLinkActive="ativa">➗ Divisões</a>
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
export class CadastrosPage {}
