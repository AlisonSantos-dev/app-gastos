/*
 * AS ROTAS: qual endereço abre qual tela.
 * É o equivalente aos @GetMapping("/caminho") do Spring.
 *
 *   /login         -> tela de login (aberta para todos)
 *   /inicio        -> tela inicial (só logado)
 *   /caixa         -> caixa de entrada (só ADMIN)
 *   /transacoes    -> lista e edição das transações (só ADMIN)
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
      // As próximas etapas entram aqui: fechamento, recebimentos, cadastros...
    ],
  },
  { path: '**', redirectTo: '' },
];
