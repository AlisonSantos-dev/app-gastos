/*
 * "ESQUECI MINHA SENHA" (aberta, sem login).
 *
 * A pessoa digita o e-mail e o app manda um link para criar uma senha nova.
 * A mensagem de sucesso é SEMPRE a mesma, exista o e-mail ou não: assim
 * ninguém consegue descobrir quem tem login no app.
 *
 * Usa o mesmo visual da tela de login (styleUrl aponta para o SCSS dela).
 */
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';

import { AcessoService } from '../../servicos/acesso.service';

@Component({
  selector: 'app-esqueci-senha-page',
  imports: [ReactiveFormsModule, RouterLink],
  styleUrl: '../login/login-page.scss',
  template: `
    <main class="pagina">
      <section class="cartao caixa-login">
        <header class="topo">
          <span class="logo" aria-hidden="true">R$</span>
          <div>
            <h1>Esqueci minha senha</h1>
            <p class="subtitulo">A gente manda um link para o seu e-mail</p>
          </div>
        </header>

        @if (enviado()) {
          <p class="aviso-info">
            Pronto! Se <strong>{{ form.controls.email.value }}</strong> tiver login no app, chega um e-mail em
            instantes com o link para criar uma senha nova. O link vale por 1 hora.
          </p>
          <p class="suave-texto">Não chegou? Olhe a caixa de spam ou peça ao administrador um convite novo.</p>
          <a routerLink="/login" class="botao primario entrar">Voltar para o login</a>
        } @else {
          @if (erro()) {
            <p class="aviso-erro" role="alert">{{ erro() }}</p>
          }
          <form [formGroup]="form" (ngSubmit)="enviar()" novalidate>
            <div class="campo">
              <label for="email">E-mail do seu login</label>
              <input id="email" type="email" formControlName="email" autocomplete="username" autofocus />
              @if (form.controls.email.touched && form.controls.email.invalid) {
                <span class="dica-erro">Informe um e-mail válido.</span>
              }
            </div>
            <button type="submit" class="botao primario entrar" [disabled]="carregando()">
              {{ carregando() ? 'Enviando...' : 'Enviar o link' }}
            </button>
          </form>
          <p class="rodape-login"><a routerLink="/login">‹ Voltar para o login</a></p>
        }
      </section>
    </main>
  `,
})
export class EsqueciSenhaPage {
  private readonly acesso = inject(AcessoService);

  readonly carregando = signal(false);
  readonly enviado = signal(false);
  readonly erro = signal<string | null>(null);

  readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
  });

  enviar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.carregando.set(true);
    this.erro.set(null);
    this.acesso.esqueciSenha(this.form.getRawValue().email.trim()).subscribe({
      next: () => {
        this.carregando.set(false);
        this.enviado.set(true);
      },
      error: (falha: HttpErrorResponse) => {
        this.carregando.set(false);
        this.erro.set(
          falha.status === 0
            ? 'Não consegui falar com a API. Tente de novo em instantes.'
            : (falha.error?.mensagem ?? 'Não consegui enviar. Tente de novo.'),
        );
      },
    });
  }
}
