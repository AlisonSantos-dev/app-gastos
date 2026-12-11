/*
 * AS ROTAS: qual endereço abre qual tela.
 * É o equivalente aos @GetMapping("/caminho") do Spring.
 *
 *   /login         -> tela de login (aberta para todos)
 *   /inicio        -> tela inicial (só logado)
 *   /              -> manda para /inicio
 *   qualquer outra -> manda para /inicio
 *
 * As telas que exigem login ficam DENTRO da "moldura" (Shell), que tem o menu.
 * O "canActivate: [authGuard]" é o porteiro: sem login, ele manda para /login.
 */
import { Routes } from '@angular/router';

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
      // As próximas etapas entram aqui: caixa, transacoes, fechamento, cadastros...
    ],
  },
  { path: '**', redirectTo: '' },
];
