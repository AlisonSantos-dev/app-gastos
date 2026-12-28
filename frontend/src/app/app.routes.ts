/*
 * AS ROTAS: qual endereço abre qual tela.
 * É o equivalente aos @GetMapping("/caminho") do Spring.
 *
 *   /login         -> tela de login (aberta para todos)
 *   /esqueci-senha -> pede o link por e-mail (aberta)
 *   /definir-senha -> a tela do link do e-mail: cria a senha (aberta)
 *   /inicio        -> tela inicial (qualquer pessoa logada)
 *   /dashboard     -> os gráficos do mês (DASHBOARD_VER; com DADOS_FAMILIA_VER vê todo mundo)
 *   /caixa         -> caixa de entrada (CAIXA_VER)
 *   /transacoes    -> "Cartão de crédito": as compras pelo mês da fatura (TRANSACOES_VER)
 *   /conta-corrente -> o extrato da conta corrente, só consulta (CONTA_CORRENTE_VER)
 *   /fechamento    -> a conta de cada pessoa no mês (FECHAMENTO_VER)
 *   /recebimentos  -> quem pagou e quem deve (RECEBIMENTOS_VER)
 *   /contestacoes  -> responder "essa compra não é minha" (CONTESTACOES_VER)
 *   /meus-meses    -> área do membro: os meses publicados da pessoa logada (MEUS_MESES_VER)
 *   /cadastros/... -> pessoas, cartões, regras, contas fixas e divisões (CADASTROS_VER)
 *   /acesso/...    -> perfis de acesso e usuários (ACESSO_ADMINISTRAR)
 *   /              -> manda para /inicio
 *   qualquer outra -> manda para /inicio
 *
 * As telas que exigem login ficam DENTRO da "moldura" (Shell), que tem o menu.
 * O "canActivate: [authGuard]" é o porteiro: sem login, ele manda para /login.
 * O "permissaoGuard('X')" é um segundo porteiro: só deixa entrar quem tem a permissão X
 * no perfil de acesso (veja a tela Acesso). É conforto: o backend confere de verdade.
 *
 * CARREGAMENTO SOB DEMANDA (lazy loading): em vez de "component: TelaX", usamos
 * "loadComponent: () => import(...)". Assim, o código de cada tela só é baixado
 * quando você abre a tela pela primeira vez.
 */
import { Routes } from '@angular/router';

import { authGuard } from './core/auth/auth.guard';
import { permissaoDaFamiliaGuard, permissaoGuard } from './core/auth/permissao.guard';
import { Shell } from './layout/shell/shell';
import { LoginPage } from './pages/login/login-page';
import { InicioPage } from './pages/inicio/inicio-page';

export const routes: Routes = [
  { path: 'login', component: LoginPage, title: 'Entrar · App Gastos' },
  // Abertas (sem o authGuard): quem usa ainda não conseguiu entrar
  {
    path: 'esqueci-senha',
    title: 'Esqueci minha senha · App Gastos',
    loadComponent: () => import('./pages/esqueci-senha/esqueci-senha-page').then((m) => m.EsqueciSenhaPage),
  },
  {
    path: 'definir-senha',
    title: 'Criar senha · App Gastos',
    loadComponent: () => import('./pages/definir-senha/definir-senha-page').then((m) => m.DefinirSenhaPage),
  },
  {
    path: '',
    component: Shell,
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'inicio' },
      { path: 'inicio', component: InicioPage, title: 'Início · App Gastos' },
      {
        // Quem não tem DADOS_FAMILIA_VER vê só a parte dele (o backend filtra pela pessoa do token)
        path: 'dashboard',
        canActivate: [permissaoGuard('DASHBOARD_VER')],
        title: 'Dashboard · App Gastos',
        loadComponent: () => import('./pages/dashboard/dashboard-page').then((m) => m.DashboardPage),
      },
      {
        path: 'caixa',
        canActivate: [permissaoGuard('CAIXA_VER')],
        title: 'Caixa · App Gastos',
        // import(...) devolve uma "promessa" do arquivo; .then pega a classe da tela
        loadComponent: () => import('./pages/caixa/caixa-page').then((m) => m.CaixaPage),
      },
      {
        path: 'transacoes',
        canActivate: [permissaoGuard('TRANSACOES_VER')],
        title: 'Cartão de crédito · App Gastos',
        loadComponent: () => import('./pages/transacoes/transacoes-page').then((m) => m.TransacoesPage),
      },
      {
        path: 'conta-corrente',
        canActivate: [permissaoDaFamiliaGuard('CONTA_CORRENTE_VER')],
        title: 'Conta corrente · App Gastos',
        loadComponent: () => import('./pages/conta-corrente/conta-corrente-page').then((m) => m.ContaCorrentePage),
      },
      {
        path: 'fechamento',
        canActivate: [permissaoGuard('FECHAMENTO_VER')],
        title: 'Fechamento · App Gastos',
        loadComponent: () => import('./pages/fechamento/fechamento-page').then((m) => m.FechamentoPage),
      },
      {
        path: 'recebimentos',
        canActivate: [permissaoGuard('RECEBIMENTOS_VER')],
        title: 'Recebimentos · App Gastos',
        loadComponent: () => import('./pages/recebimentos/recebimentos-page').then((m) => m.RecebimentosPage),
      },
      {
        path: 'contestacoes',
        canActivate: [permissaoGuard('CONTESTACOES_VER')],
        title: 'Contestações · App Gastos',
        loadComponent: () => import('./pages/contestacoes/contestacoes-page').then((m) => m.ContestacoesPage),
      },
      // Área do membro: o backend só devolve os dados DA PESSOA do token
      {
        path: 'meus-meses',
        canActivate: [permissaoGuard('MEUS_MESES_VER')],
        title: 'Meus meses · App Gastos',
        loadComponent: () => import('./pages/membro/meus-meses/meus-meses-page').then((m) => m.MeusMesesPage),
      },
      {
        // ":competencia" é um pedaço variável da URL, como o @PathVariable do Spring
        path: 'meus-meses/:competencia',
        canActivate: [permissaoGuard('MEUS_MESES_VER')],
        title: 'Detalhe do mês · App Gastos',
        loadComponent: () => import('./pages/membro/mes-detalhe/mes-detalhe-page').then((m) => m.MesDetalhePage),
      },
      {
        path: 'cadastros',
        canActivate: [permissaoDaFamiliaGuard('CADASTROS_VER')],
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
        ],
      },
      {
        path: 'acesso',
        canActivate: [permissaoGuard('ACESSO_ADMINISTRAR')],
        loadComponent: () => import('./pages/acesso/acesso-page').then((m) => m.AcessoPage),
        children: [
          { path: '', pathMatch: 'full', redirectTo: 'perfis' },
          {
            path: 'perfis',
            title: 'Perfis de acesso · App Gastos',
            loadComponent: () => import('./pages/acesso/perfis/perfis-acesso').then((m) => m.PerfisAcesso),
          },
          {
            path: 'usuarios',
            title: 'Usuários · App Gastos',
            loadComponent: () => import('./pages/acesso/usuarios/usuarios-acesso').then((m) => m.UsuariosAcesso),
          },
        ],
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
