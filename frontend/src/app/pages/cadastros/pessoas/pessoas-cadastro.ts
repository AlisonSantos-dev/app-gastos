/*
 * CADASTRO DE PESSOAS: quem divide os gastos com você.
 *
 *   - Nome e cor (a cor aparece no Início, no Fechamento e nas etiquetas).
 *   - Tipo: PESSOA ou GRUPO (ex.: "Spotify Família").
 *   - Nome no extrato: como o nome dela aparece num Pix recebido
 *     (é o que gera as sugestões na tela de Recebimentos).
 *   - Titular: a dona dos cartões (você).
 *
 * Desativar não apaga: a pessoa some das listas, mas o histórico continua.
 */
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { PessoaService } from '../../../servicos/pessoa.service';
import { PedidoPessoa, Pessoa } from '../../../shared/modelos';

function vazio(): PedidoPessoa {
  return { nome: '', tipo: 'PESSOA', cor: '#60A5FA', nomeNoExtrato: null, ativo: true, titular: false };
}

@Component({
  selector: 'app-pessoas-cadastro',
  imports: [FormsModule],
  templateUrl: './pessoas-cadastro.html',
})
export class PessoasCadastro {
  private readonly pessoaService = inject(PessoaService);

  readonly pessoas = signal<Pessoa[]>([]);
  readonly mostrarInativas = signal(false);
  readonly erro = signal<string | null>(null);
  readonly mensagem = signal<string | null>(null);
  readonly salvando = signal(false);

  /** null = formulário fechado; 0 = nova pessoa; outro número = editando aquela pessoa */
  readonly editandoId = signal<number | null>(null);
  form: PedidoPessoa = vazio();

  constructor() {
    this.carregar();
  }

  carregar(): void {
    this.pessoaService.listar(this.mostrarInativas()).subscribe({
      next: (lista) => this.pessoas.set(lista),
      error: () => this.erro.set('Não consegui carregar as pessoas.'),
    });
  }

  alternarInativas(): void {
    this.mostrarInativas.update((v) => !v);
    this.carregar();
  }

  nova(): void {
    this.form = vazio();
    this.editandoId.set(0);
    this.erro.set(null);
  }

  editar(p: Pessoa): void {
    // { ...p } copia os campos para o formulário (mexer no form não mexe na lista)
    this.form = {
      nome: p.nome,
      tipo: p.tipo === 'GRUPO' ? 'GRUPO' : 'PESSOA',
      cor: p.cor ?? '#9aa3b2', // o seletor de cor precisa de alguma cor
      nomeNoExtrato: p.nomeNoExtrato,
      ativo: p.ativo,
      titular: p.titular,
    };
    this.editandoId.set(p.id);
    this.erro.set(null);
  }

  cancelar(): void {
    this.editandoId.set(null);
  }

  salvar(): void {
    if (!this.form.nome.trim()) {
      this.erro.set('Informe o nome.');
      return;
    }
    const pedido: PedidoPessoa = {
      ...this.form,
      nome: this.form.nome.trim(),
      nomeNoExtrato: this.form.nomeNoExtrato?.trim() || null,
    };
    const id = this.editandoId();
    const chamada = id ? this.pessoaService.atualizar(id, pedido) : this.pessoaService.criar(pedido);

    this.salvando.set(true);
    chamada.subscribe({
      next: (salva) => {
        this.salvando.set(false);
        this.editandoId.set(null);
        this.mostrar(`${salva.nome} salva.`);
        this.carregar();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  desativar(p: Pessoa): void {
    if (!confirm(`Desativar ${p.nome}? Ela some das listas, mas o histórico continua.`)) return;
    this.pessoaService.desativar(p.id).subscribe({
      next: () => {
        this.mostrar(`${p.nome} desativada.`);
        this.carregar();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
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
