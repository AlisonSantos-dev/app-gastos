/*
 * AS ROTAS: qual endereço abre qual tela.
 * É o equivalente aos @GetMapping("/caminho") do Spring.
 *
 *   /login         -> tela de login (aberta para todos)
 *   /inicio        -> tela inicial (só logado)
 *   /caixa         -> caixa de entrada (só ADMIN)
 *   /transacoes    -> lista e edição das transações (só ADMIN)
 *   /fechamento    -> a conta de cada pessoa no mês (só ADMIN)
 *   /recebimentos  -> quem pagou e quem deve (só ADMIN)
 *   /cadastros/... -> pessoas, cartões, regras, contas fixas, divisões e usuários (só ADMIN)
 *   /              -> manda para /inicio
 *   qualquer outra -> manda para /inicio
 *
 * As telas que exigem login ficam DENTRO da "moldura" (Shell), que tem o menu.
 * O "canActivate: [authGuard]" é o porteiro: sem login, ele manda para /login.
 * O "adminGuard" é um segundo porteiro: só deixa ADMIN entrar.
 *
 * NOVIDADE (Etapa 27): CARREGAMENTO SOB DEMANDA (lazy loading).
 * Em vez de "component: TelaX", usamos "loadComponent: () => import(...)".
 * Assim, o código de cada tela só é baixado quando você abre a tela pela
 * primeira vez. O app abre mais rápido (principalmente no celular), e o
 * aviso "bundle initial exceeded maximum budget" do build some.
 * O login, o Shell e o Início continuam "normais", porque são o que todo
 * mundo vê primeiro.
 */
import { Routes } from '@angular/router';

import { adminGuard } from './core/auth/admin.guard';
import { authGuard } from './core/auth/auth.guard';
import { Shell } from './layout/shell/shell';
import { LoginPage } from './pages/login/login-page';
import { InicioPage } from './pages/inicio/inicio-page';

export const routes: Routes = [
  { path: 'login', component: LoginPage, title: 'Entrar · App Gastos' },
  {
    path: '',
    component: Shell,
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'inicio' },
      { path: 'inicio', component: InicioPage, title: 'Início · App Gastos' },
      {
        path: 'caixa',
        canActivate: [adminGuard],
        title: 'Caixa · App Gastos',
        // import(...) devolve uma "promessa" do arquivo; .then pega a classe da tela
        loadComponent: () => import('./pages/caixa/caixa-page').then((m) => m.CaixaPage),
      },
      {
        path: 'transacoes',
        canActivate: [adminGuard],
        title: 'Transações · App Gastos',
        loadComponent: () => import('./pages/transacoes/transacoes-page').then((m) => m.TransacoesPage),
      },
      {
        path: 'fechamento',
        canActivate: [adminGuard],
        title: 'Fechamento · App Gastos',
        loadComponent: () => import('./pages/fechamento/fechamento-page').then((m) => m.FechamentoPage),
      },
      {
        path: 'recebimentos',
        canActivate: [adminGuard],
        title: 'Recebimentos · App Gastos',
        loadComponent: () => import('./pages/recebimentos/recebimentos-page').then((m) => m.RecebimentosPage),
      },
      {
        path: 'cadastros',
        canActivate: [adminGuard],
        loadComponent: () => import('./pages/cadastros/cadastros-page').then((m) => m.CadastrosPage),
        // ROTAS FILHAS: aparecem no <router-outlet /> da CadastrosPage
        children: [
          { path: '', pathMatch: 'full', redirectTo: 'pessoas' },
          {
            path: 'pessoas',
            title: 'Pessoas · App Gastos',
            loadComponent: () => import('./pages/cadastros/pessoas/pessoas-cadastro').then((m) => m.PessoasCadastro),
          },
          {
            path: 'cartoes',
            title: 'Cartões · App Gastos',
            loadComponent: () => import('./pages/cadastros/cartoes/cartoes-cadastro').then((m) => m.CartoesCadastro),
          },
          {
            path: 'regras',
            title: 'Regras · App Gastos',
            loadComponent: () => import('./pages/cadastros/regras/regras-cadastro').then((m) => m.RegrasCadastro),
          },
          {
            path: 'contas-fixas',
            title: 'Contas fixas · App Gastos',
            loadComponent: () =>
              import('./pages/cadastros/contas-fixas/contas-fixas-cadastro').then((m) => m.ContasFixasCadastro),
          },
          {
            path: 'divisoes',
            title: 'Divisões · App Gastos',
            loadComponent: () => import('./pages/cadastros/divisoes/divisoes-cadastro').then((m) => m.DivisoesCadastro),
          },
          {
            path: 'usuarios',
            title: 'Usuários · App Gastos',
            loadComponent: () => import('./pages/cadastros/usuarios/usuarios-cadastro').then((m) => m.UsuariosCadastro),
          },
        ],
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
