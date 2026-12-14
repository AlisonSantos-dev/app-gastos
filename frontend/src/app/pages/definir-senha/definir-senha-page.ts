/*
 * "CRIAR SENHA" (aberta, sem login): a tela do link que chega por e-mail.
 *
 *   /definir-senha?codigo=Xk9...
 *
 * 1. Confere o link na API (se venceu ou já foi usado, avisa).
 * 2. Mostra "Olá, Gabriella!" e o formulário: senha e confirmação.
 * 3. Salva e manda para o login, com o aviso "senha criada".
 *
 * O "codigo" chega como input() direto da URL (withComponentInputBinding),
 * como o @RequestParam do Spring.
 */
import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';

import { AcessoService } from '../../servicos/acesso.service';
import { InfoLinkSenha } from '../../shared/modelos';
import { senhaFraca } from '../../shared/senha';

@Component({
  selector: 'app-definir-senha-page',
  imports: [FormsModule, RouterLink],
  styleUrl: '../login/login-page.scss',
  template: `
    <main class="pagina">
      <section class="cartao caixa-login">
        <header class="topo">
          <span class="logo" aria-hidden="true">R$</span>
          <div>
            <h1>{{ info()?.tipo === 'CONVITE' ? 'Criar sua senha' : 'Nova senha' }}</h1>
            <p class="subtitulo">App Gastos</p>
          </div>
        </header>

        @if (carregando()) {
          <p class="suave-texto">Conferindo o link...</p>
        } @else if (linkInvalido()) {
          <p class="aviso-erro" role="alert">{{ linkInvalido() }}</p>
          <a routerLink="/esqueci-senha" class="botao primario entrar">Pedir um link novo</a>
          <p class="rodape-login"><a routerLink="/login">‹ Voltar para o login</a></p>
        } @else if (info(); as i) {
          <p class="aviso-info">
            Olá, <strong>{{ i.nome }}</strong>! Crie a senha do login <strong>{{ i.email }}</strong>.
          </p>
          @if (erro()) {
            <p class="aviso-erro" role="alert">{{ erro() }}</p>
          }
          <form (ngSubmit)="salvar()" novalidate>
            <!-- o e-mail escondido ajuda o gerenciador de senhas do celular a salvar certo -->
            <input type="email" name="usuario" [value]="i.email" autocomplete="username" hidden />
            <div class="campo">
              <label for="senha">Senha nova</label>
              <div class="senha">
                <input id="senha" name="senha" [type]="mostrar() ? 'text' : 'password'" [(ngModel)]="senha"
                       autocomplete="new-password" autofocus />
                <button type="button" class="ver-senha" (click)="mostrar.set(!mostrar())">
                  {{ mostrar() ? 'Esconder' : 'Mostrar' }}
                </button>
              </div>
              <small class="suave-texto">8+ caracteres, com letras e números.</small>
            </div>
            <div class="campo">
              <label for="confirmacao">Repita a senha</label>
              <input id="confirmacao" name="confirmacao" [type]="mostrar() ? 'text' : 'password'"
                     [(ngModel)]="confirmacao" autocomplete="new-password" />
            </div>
            <button type="submit" class="botao primario entrar" [disabled]="salvando()">
              {{ salvando() ? 'Salvando...' : 'Salvar senha' }}
            </button>
          </form>
        }
      </section>
    </main>
  `,
})
export class DefinirSenhaPage implements OnInit {
  private readonly acesso = inject(AcessoService);
  private readonly router = inject(Router);

  /** ?codigo=... da URL */
  readonly codigo = input<string>();

  readonly info = signal<InfoLinkSenha | null>(null);
  readonly carregando = signal(true);
  readonly linkInvalido = signal<string | null>(null);
  readonly erro = signal<string | null>(null);
  readonly salvando = signal(false);
  readonly mostrar = signal(false);

  senha = '';
  confirmacao = '';

  ngOnInit(): void {
    const codigo = this.codigo();
    if (!codigo) {
      this.carregando.set(false);
      this.linkInvalido.set('O link está incompleto. Abra de novo pelo e-mail ou peça um link novo.');
      return;
    }
    this.acesso.consultarLink(codigo).subscribe({
      next: (i) => {
        this.info.set(i);
        this.carregando.set(false);
      },
      error: (falha: HttpErrorResponse) => {
        this.carregando.set(false);
        this.linkInvalido.set(falha.error?.mensagem ?? 'Este link não vale mais. Peça um novo.');
      },
    });
  }

  salvar(): void {
    const problema = senhaFraca(this.senha);
    if (problema) {
      this.erro.set(problema);
      return;
    }
    if (this.senha !== this.confirmacao) {
      this.erro.set('As duas senhas não são iguais.');
      return;
    }
    this.salvando.set(true);
    this.erro.set(null);
    this.acesso.definirSenha(this.codigo()!, this.senha).subscribe({
      next: () => {
        this.senha = '';
        this.confirmacao = '';
        this.router.navigate(['/login'], { queryParams: { senhaCriada: 1 } });
      },
      error: (falha: HttpErrorResponse) => {
        this.salvando.set(false);
        this.erro.set(falha.error?.mensagem ?? 'Não consegui salvar. Tente de novo.');
      },
    });
  }
}
