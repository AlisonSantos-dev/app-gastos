/*
 * O COMPONENTE RAIZ: a primeira coisa que o Angular desenha (a tag <app-root> do index.html).
 *
 * Ele não tem conteúdo próprio: só o <router-outlet />, que é o "espaço" onde
 * o Angular coloca a tela da rota atual (login, início...).
 */
import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  template: `<router-outlet />`,
})
export class App {}
