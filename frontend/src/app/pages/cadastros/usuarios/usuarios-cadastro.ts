/*
 * CADASTRO DE USUÁRIOS: os logins do app.
 *
 *   - ADMIN: vê e mexe em tudo (você).
 *   - MEMBRO: vê só a área dele (os meses dele, e os grupos de contas
 *     que você liberou). Precisa estar ligado a uma PESSOA.
 *
 * Senhas: no mínimo 8 caracteres, com letras e números. Ninguém consegue
 * VER uma senha (nem você): dá só para definir uma nova.
 */
import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { AuthService } from '../../../core/auth/auth.service';
import { Usuario } from '../../../core/auth/auth.models';
import { PessoaService } from '../../../servicos/pessoa.service';
import { UsuarioService } from '../../../servicos/usuario.service';
import { PedidoUsuario, Pessoa } from '../../../shared/modelos';

/** A mesma regra do backend (SenhaForte), para avisar antes de enviar */
function senhaFraca(senha: string): string | null {
  if (senha.length < 8) return 'A senha precisa ter pelo menos 8 caracteres.';
  if (senha.length > 72) return 'A senha pode ter no máximo 72 caracteres.';
  // \p{L} = qualquer letra (inclusive com acento), como o Character.isLetter do Java
  if (!/\p{L}/u.test(senha) || !/\d/.test(senha)) return 'A senha precisa ter letras e números.';
  return null;
}

@Component({
  selector: 'app-usuarios-cadastro',
  imports: [FormsModule, DatePipe],
  templateUrl: './usuarios-cadastro.html',
})
export class UsuariosCadastro {
  private readonly usuarioService = inject(UsuarioService);
  private readonly pessoaService = inject(PessoaService);
  private readonly auth = inject(AuthService);

  readonly usuarios = signal<Usuario[]>([]);
  readonly pessoas = signal<Pessoa[]>([]);
  readonly erro = signal<string | null>(null);
  readonly mensagem = signal<string | null>(null);
  readonly salvando = signal(false);

  /** Quem está logado (não dá para desativar a si mesmo) */
  readonly meuId = computed(() => this.auth.usuario()?.id ?? null);

  // Formulário "novo usuário"
  readonly criando = signal(false);
  form: PedidoUsuario = { email: '', senha: '', perfil: 'MEMBRO', pessoaId: null };

  // Formulário "nova senha" (de qual usuário)
  readonly trocandoSenhaDe = signal<Usuario | null>(null);
  novaSenha = '';

  constructor() {
    this.pessoaService.listar().subscribe({ next: (l) => this.pessoas.set(l) });
    this.carregar();
  }

  carregar(): void {
    this.usuarioService.listar().subscribe({
      next: (l) => this.usuarios.set(l),
      error: () => this.erro.set('Não consegui carregar os usuários.'),
    });
  }

  // ======================================================= criar

  abrirCriacao(): void {
    this.form = { email: '', senha: '', perfil: 'MEMBRO', pessoaId: null };
    this.trocandoSenhaDe.set(null);
    this.criando.set(true);
    this.erro.set(null);
  }

  criar(): void {
    const problema = senhaFraca(this.form.senha);
    if (!this.form.email.trim()) {
      this.erro.set('Informe o e-mail.');
      return;
    }
    if (problema) {
      this.erro.set(problema);
      return;
    }
    if (this.form.perfil === 'MEMBRO' && !this.form.pessoaId) {
      this.erro.set('Membro precisa estar ligado a uma pessoa.');
      return;
    }
    this.salvando.set(true);
    this.usuarioService.criar({ ...this.form, email: this.form.email.trim() }).subscribe({
      next: (u) => {
        this.salvando.set(false);
        this.criando.set(false);
        this.form.senha = ''; // não deixa a senha parada na memória
        this.mostrar(`Login de ${u.email} criado.`);
        this.carregar();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  // ======================================================= senha

  abrirSenha(u: Usuario): void {
    this.criando.set(false);
    this.novaSenha = '';
    this.trocandoSenhaDe.set(u);
    this.erro.set(null);
  }

  salvarSenha(): void {
    const u = this.trocandoSenhaDe();
    if (!u) return;
    const problema = senhaFraca(this.novaSenha);
    if (problema) {
      this.erro.set(problema);
      return;
    }
    this.salvando.set(true);
    this.usuarioService.redefinirSenha(u.id, this.novaSenha).subscribe({
      next: () => {
        this.salvando.set(false);
        this.trocandoSenhaDe.set(null);
        this.novaSenha = '';
        this.mostrar(`Senha de ${u.email} trocada.`);
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  // ======================================================= ativar / desativar

  desativar(u: Usuario): void {
    if (!confirm(`Desativar o login de ${u.email}? A pessoa não consegue mais entrar.`)) return;
    this.usuarioService.desativar(u.id).subscribe({
      next: () => {
        this.mostrar('Login desativado.');
        this.carregar();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  reativar(u: Usuario): void {
    this.usuarioService.reativar(u.id).subscribe({
      next: () => {
        this.mostrar('Login reativado.');
        this.carregar();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  fechar(): void {
    this.criando.set(false);
    this.trocandoSenhaDe.set(null);
    this.form.senha = '';
    this.novaSenha = '';
  }

  private falhou(falha: HttpErrorResponse): void {
    this.salvando.set(false);
    this.erro.set(falha.error?.mensagem ?? 'Não consegui salvar.');
  }

  private mostrar(texto: string): void {
    this.mensagem.set(texto);
    setTimeout(() => this.mensagem() === texto && this.mensagem.set(null), 4000);
  }
}
