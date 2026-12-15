/*
 * A "MOLDURA" do app logado: menu lateral + barra de cima + o espaço da tela atual.
 *
 * Todas as telas que exigem login ficam DENTRO dela (veja "children" no app.routes.ts).
 * O <router-outlet /> do shell.html é onde a tela da rota aparece.
 */
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';

/** Um item do menu */
interface ItemMenu {
  rotulo: string;
  icone: string;    // um emoji simples, por enquanto
  rota: string;
  pronto: boolean;  // false = aparece como "em breve" (tela das próximas etapas)
}

// Menu de quem administra (você)
const MENU_ADMIN: ItemMenu[] = [
  { rotulo: 'Início', icone: '🏠', rota: '/inicio', pronto: true },
  { rotulo: 'Dashboard', icone: '📈', rota: '/dashboard', pronto: true },
  { rotulo: 'Caixa', icone: '📥', rota: '/caixa', pronto: true },
  { rotulo: 'Cartão de crédito', icone: '💳', rota: '/transacoes', pronto: true },
  { rotulo: 'Conta corrente', icone: '🏦', rota: '/conta-corrente', pronto: true },
  { rotulo: 'Fechamento', icone: '📊', rota: '/fechamento', pronto: true },
  { rotulo: 'Recebimentos', icone: '💰', rota: '/recebimentos', pronto: true },
  { rotulo: 'Contestações', icone: '🗣️', rota: '/contestacoes', pronto: true },
  { rotulo: 'Cadastros', icone: '⚙️', rota: '/cadastros', pronto: true },
];

// Menu de quem é membro (Gabi, mãe, pai): só o que é dele
const MENU_MEMBRO: ItemMenu[] = [
  { rotulo: 'Início', icone: '🏠', rota: '/inicio', pronto: true },
  { rotulo: 'Meus meses', icone: '📅', rota: '/meus-meses', pronto: true },
  { rotulo: 'Dashboard', icone: '📈', rota: '/dashboard', pronto: true },
];

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  protected readonly auth = inject(AuthService);

  // No celular, o menu fica escondido e abre pelo botão ☰
  readonly menuAberto = signal(false);

  // O menu muda conforme o perfil de quem está logado
  readonly itens = computed(() => (this.auth.ehAdmin() ? MENU_ADMIN : MENU_MEMBRO));

  // A primeira letra do nome, para a "bolinha" do usuário
  readonly inicial = computed(() => this.auth.nome().charAt(0).toUpperCase() || '?');

  alternarMenu(): void {
    this.menuAberto.update((aberto) => !aberto);
  }

  fecharMenu(): void {
    this.menuAberto.set(false);
  }
}
