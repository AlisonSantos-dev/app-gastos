/*
 * CADASTRO DE USUÁRIOS: os logins do app.
 *
 *   - ADMIN: vê e mexe em tudo (você).
 *   - MEMBRO: vê só a área dele (os meses dele, e os grupos de contas
 *     que você liberou). Precisa estar ligado a uma PESSOA.
 *
 * Senhas: no mínimo 8 caracteres, com letras e números. Ninguém consegue
 * VER uma senha (nem você): dá só para definir uma nova.
 *
 * CONVITE (Etapa 29): o jeito recomendado. Você cria o login SEM senha e o
 * app manda um e-mail para a pessoa criar a dela. O botão "✉️ Convite"
 * também serve para quem esqueceu a senha.
 */
import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { AuthService } from '../../../core/auth/auth.service';
import { Usuario } from '../../../core/auth/auth.models';
import { PessoaService } from '../../../servicos/pessoa.service';
import { UsuarioService } from '../../../servicos/usuario.service';
import { ConviteResposta, PedidoUsuario, Pessoa } from '../../../shared/modelos';
import { senhaFraca } from '../../../shared/senha';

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

  // Resultado do último convite (com o link, para copiar se precisar)
  readonly convite = signal<ConviteResposta | null>(null);
  readonly enviandoConvite = signal<number | null>(null);
  readonly copiado = signal(false);

  // Formulário "editar e-mail" (de qual usuário)
  readonly editandoEmailDe = signal<Usuario | null>(null);
  novoEmail = '';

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
    this.editandoEmailDe.set(null);
    this.criando.set(true);
    this.erro.set(null);
  }

  criar(): void {
    // Senha em branco = convite por e-mail (a pessoa cria a dela)
    const comSenha = this.form.senha.length > 0;
    const problema = comSenha ? senhaFraca(this.form.senha) : null;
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
        this.carregar();
        if (comSenha) {
          this.mostrar(`Login de ${u.email} criado.`);
        } else {
          this.convidar(u); // sem senha: já manda o convite
        }
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  // ======================================================= e-mail

  abrirEmail(u: Usuario): void {
    this.criando.set(false);
    this.trocandoSenhaDe.set(null);
    this.novoEmail = u.email;
    this.editandoEmailDe.set(u);
    this.erro.set(null);
  }

  salvarEmail(): void {
    const u = this.editandoEmailDe();
    if (!u) return;
    if (!this.novoEmail.trim()) {
      this.erro.set('Informe o e-mail.');
      return;
    }
    this.salvando.set(true);
    this.usuarioService.alterarEmail(u.id, this.novoEmail.trim()).subscribe({
      next: (atualizado) => {
        this.salvando.set(false);
        this.editandoEmailDe.set(null);
        this.mostrar(`E-mail trocado para ${atualizado.email}. Se for preciso, mande o convite de novo.`);
        this.carregar();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  // ======================================================= senha

  abrirSenha(u: Usuario): void {
    this.criando.set(false);
    this.editandoEmailDe.set(null);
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

  // ======================================================= convite por e-mail

  convidar(u: Usuario): void {
    this.erro.set(null);
    this.convite.set(null);
    this.copiado.set(false);
    this.enviandoConvite.set(u.id);
    this.usuarioService.convidar(u.id).subscribe({
      next: (resposta) => {
        this.enviandoConvite.set(null);
        this.convite.set(resposta);
      },
      error: (falha: HttpErrorResponse) => {
        this.enviandoConvite.set(null);
        this.falhou(falha);
      },
    });
  }

  /** Copia o link do convite (para mandar pelo WhatsApp, se o e-mail falhar) */
  copiarLink(link: string): void {
    navigator.clipboard.writeText(link).then(() => this.copiado.set(true));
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
    this.editandoEmailDe.set(null);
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
