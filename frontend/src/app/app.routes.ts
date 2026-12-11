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
 *   /cadastros/... -> pessoas, cartões e regras (só ADMIN), com rotas filhas
 *   /              -> manda para /inicio
 *   qualquer outra -> manda para /inicio
 *
 * As telas que exigem login ficam DENTRO da "moldura" (Shell), que tem o menu.
 * O "canActivate: [authGuard]" é o porteiro: sem login, ele manda para /login.
 * O "adminGuard" é um segundo porteiro: só deixa ADMIN entrar.
 */
import { Routes } from '@angular/router';

import { adminGuard } from './core/auth/admin.guard';
import { authGuard } from './core/auth/auth.guard';
import { Shell } from './layout/shell/shell';
import { LoginPage } from './pages/login/login-page';
import { InicioPage } from './pages/inicio/inicio-page';
import { CaixaPage } from './pages/caixa/caixa-page';
import { TransacoesPage } from './pages/transacoes/transacoes-page';
import { FechamentoPage } from './pages/fechamento/fechamento-page';
import { RecebimentosPage } from './pages/recebimentos/recebimentos-page';
import { CadastrosPage } from './pages/cadastros/cadastros-page';
import { PessoasCadastro } from './pages/cadastros/pessoas/pessoas-cadastro';
import { CartoesCadastro } from './pages/cadastros/cartoes/cartoes-cadastro';
import { RegrasCadastro } from './pages/cadastros/regras/regras-cadastro';

export const routes: Routes = [
  { path: 'login', component: LoginPage, title: 'Entrar · App Gastos' },
  {
    path: '',
    component: Shell,
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'inicio' },
      { path: 'inicio', component: InicioPage, title: 'Início · App Gastos' },
      { path: 'caixa', component: CaixaPage, canActivate: [adminGuard], title: 'Caixa · App Gastos' },
      {
        path: 'transacoes',
        component: TransacoesPage,
        canActivate: [adminGuard],
        title: 'Transações · App Gastos',
      },
      {
        path: 'fechamento',
        component: FechamentoPage,
        canActivate: [adminGuard],
        title: 'Fechamento · App Gastos',
      },
      {
        path: 'recebimentos',
        component: RecebimentosPage,
        canActivate: [adminGuard],
        title: 'Recebimentos · App Gastos',
      },
      {
        path: 'cadastros',
        component: CadastrosPage,
        canActivate: [adminGuard],
        // ROTAS FILHAS: aparecem no <router-outlet /> da CadastrosPage
        children: [
          { path: '', pathMatch: 'full', redirectTo: 'pessoas' },
          { path: 'pessoas', component: PessoasCadastro, title: 'Pessoas · App Gastos' },
          { path: 'cartoes', component: CartoesCadastro, title: 'Cartões · App Gastos' },
          { path: 'regras', component: RegrasCadastro, title: 'Regras · App Gastos' },
        ],
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
