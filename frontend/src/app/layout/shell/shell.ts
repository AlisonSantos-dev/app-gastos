/*
 * A "MOLDURA" do app logado: menu lateral + barra de cima + o espaço da tela atual.
 *
 * Todas as telas que exigem login ficam DENTRO dela (veja "children" no app.routes.ts).
 * O <router-outlet /> do shell.html é onde a tela da rota aparece.
 */
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';

/** Um item do menu */
interface ItemMenu {
  rotulo: string;
  icone: string;       // um emoji simples, por enquanto
  rota: string;
  familia?: boolean;   // além da permissão, exige DADOS_FAMILIA_VER (dados que não são de uma pessoa só)
  permissao?: string;  // o item só aparece para quem tem esta permissão (sem ela: todo mundo logado)
}

// Um menu só: cada item aparece conforme as permissões do perfil de quem está logado
const MENU: ItemMenu[] = [
  { rotulo: 'Início', icone: '🏠', rota: '/inicio' },
  { rotulo: 'Dashboard', icone: '📈', rota: '/dashboard', permissao: 'DASHBOARD_VER' },
  { rotulo: 'Meus meses', icone: '📅', rota: '/meus-meses', permissao: 'MEUS_MESES_VER' },
  { rotulo: 'Caixa', icone: '📥', rota: '/caixa', permissao: 'CAIXA_VER' },
  { rotulo: 'Cartão de crédito', icone: '💳', rota: '/transacoes', permissao: 'TRANSACOES_VER' },
  { rotulo: 'Conta corrente', icone: '🏦', rota: '/conta-corrente', permissao: 'CONTA_CORRENTE_VER', familia: true },
  { rotulo: 'Fechamento', icone: '📊', rota: '/fechamento', permissao: 'FECHAMENTO_VER' },
  { rotulo: 'Recebimentos', icone: '💰', rota: '/recebimentos', permissao: 'RECEBIMENTOS_VER' },
  { rotulo: 'Contestações', icone: '🗣️', rota: '/contestacoes', permissao: 'CONTESTACOES_VER' },
  { rotulo: 'Cadastros', icone: '⚙️', rota: '/cadastros', permissao: 'CADASTROS_VER', familia: true },
  { rotulo: 'Acesso', icone: '🔐', rota: '/acesso', permissao: 'ACESSO_ADMINISTRAR' },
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

  // O menu muda conforme as permissões do perfil (e acompanha se elas mudarem)
  readonly itens = computed(() => MENU.filter(
      (item) => (!item.permissao || this.auth.pode(item.permissao)) && (!item.familia || this.auth.veFamilia()),
    ));

  // A primeira letra do nome, para a "bolinha" do usuário
  readonly inicial = computed(() => this.auth.nome().charAt(0).toUpperCase() || '?');

  constructor() {
    // Ao abrir o app e sempre que a aba volta ao foco, confere o que o perfil pode agora:
    // se o administrador mudou o seu perfil, o menu acompanha sem precisar sair e entrar.
    this.auth.atualizarPermissoes();
    const aoVoltarParaAba = () => {
      if (document.visibilityState === 'visible') {
        this.auth.atualizarPermissoes();
      }
    };
    document.addEventListener('visibilitychange', aoVoltarParaAba);
    inject(DestroyRef).onDestroy(() => document.removeEventListener('visibilitychange', aoVoltarParaAba));
  }

  alternarMenu(): void {
    this.menuAberto.update((aberto) => !aberto);
  }

  fecharMenu(): void {
    this.menuAberto.set(false);
  }
}
