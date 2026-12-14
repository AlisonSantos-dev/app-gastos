/*
 * A TELA DE LOGIN.
 *
 * Um componente tem 3 partes:
 *   - esta classe (a lógica),
 *   - login-page.html (o que aparece),
 *   - login-page.scss (o estilo, que vale SÓ para esta tela).
 */
import { Component, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';
import { ErroApi } from '../../core/auth/auth.models';

@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, RouterLink], // [formGroup]/formControlName e o link "Esqueci minha senha"
  templateUrl: './login-page.html',
  styleUrl: './login-page.scss',
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  /*
   * input() recebe valores de fora. Aqui, vêm da URL:
   *   /login?voltar=/caixa  -> voltar() === '/caixa'
   *   /login?expirou=1      -> expirou() === '1'
   *   /login?senhaCriada=1  -> veio da tela "Criar senha"
   * (quem liga a URL aos inputs é o withComponentInputBinding() do app.config.ts)
   */
  readonly voltar = input<string>();
  readonly expirou = input<string>();
  readonly senhaCriada = input<string>();

  // Estado da tela (signals: a tela se atualiza sozinha quando mudam)
  readonly carregando = signal(false);
  readonly erro = signal<string | null>(null);
  readonly mostrarSenha = signal(false);

  /*
   * O formulário: cada campo com suas regras (como o @NotBlank e o @Email do Java).
   * "nonNullable" garante que o valor nunca é null (no máximo, texto vazio).
   */
  readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    senha: ['', [Validators.required]],
  });

  constructor() {
    // Se já está logado, não faz sentido ver o login: vai direto para o início
    if (this.auth.token()) {
      this.router.navigateByUrl('/inicio');
    }
  }

  /** Chamado quando a pessoa clica em "Entrar" (ou aperta Enter) */
  entrar(): void {
    // Campos inválidos: marca todos como "tocados" para as mensagens aparecerem
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.carregando.set(true);
    this.erro.set(null);

    this.auth.login(this.form.getRawValue()).subscribe({
      // Deu certo: vai para onde a pessoa queria ir (ou para o início)
      next: () => {
        this.carregando.set(false);
        this.router.navigateByUrl(this.voltar() || '/inicio');
      },
      // Deu erro: traduz o status para uma mensagem amigável
      error: (falha: HttpErrorResponse) => {
        this.carregando.set(false);
        this.erro.set(this.mensagemDeErro(falha));
      },
    });
  }

  private mensagemDeErro(falha: HttpErrorResponse): string {
    const corpo = falha.error as ErroApi | null;
    switch (falha.status) {
      case 0:
        // status 0 = nem chegou na API (backend desligado, ou CORS bloqueou)
        return 'Não consegui falar com a API. Confira se o backend está rodando no IntelliJ.';
      case 401:
        return corpo?.mensagem ?? 'E-mail ou senha inválidos.';
      case 429:
        return corpo?.mensagem ?? 'Muitas tentativas erradas. Espere alguns minutos e tente de novo.';
      default:
        return corpo?.mensagem ?? `Erro inesperado (${falha.status}). Tente de novo.`;
    }
  }
}
