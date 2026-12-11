/*
 * CARTÕES E CONTAS: configurar o que veio da sincronização.
 *
 * CONTA (Santander, Nubank, Itaú...):
 *   - banco e nome de exibição, dono padrão (para lançamentos da conta corrente), ativa.
 *
 * CARTÃO (os finais 4948, 3145, 7925...):
 *   - apelido ("Físico Marlene"), tipo (físico/virtual), cor;
 *   - modo do dono:
 *       FIXO      -> toda compra deste cartão é do dono padrão (ex.: cartão da Gabi);
 *       PERGUNTAR -> cartão compartilhado: a compra cai na Caixa "sem dono",
 *                    com atalhos para os candidatos (ex.: Nubank virtual: pai e mãe).
 */
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { CartaoService } from '../../../servicos/cartao.service';
import { PessoaService } from '../../../servicos/pessoa.service';
import { Cartao, Conta, PedidoCartao, PedidoConta, Pessoa } from '../../../shared/modelos';

@Component({
  selector: 'app-cartoes-cadastro',
  imports: [FormsModule],
  templateUrl: './cartoes-cadastro.html',
})
export class CartoesCadastro {
  private readonly cartaoService = inject(CartaoService);
  private readonly pessoaService = inject(PessoaService);

  readonly contas = signal<Conta[]>([]);
  readonly cartoes = signal<Cartao[]>([]);
  readonly pessoas = signal<Pessoa[]>([]);
  readonly erro = signal<string | null>(null);
  readonly mensagem = signal<string | null>(null);
  readonly salvando = signal(false);

  // Formulário de conta
  readonly contaEditando = signal<Conta | null>(null);
  formConta: PedidoConta = { banco: '', nome: '', donoPadraoId: null, ativa: true };

  // Formulário de cartão
  readonly cartaoEditando = signal<Cartao | null>(null);
  formCartao: PedidoCartao = { apelido: null, tipo: null, cor: null, modoDono: 'FIXO', donoPadraoId: null, candidatosIds: [] };

  constructor() {
    this.pessoaService.listar().subscribe({ next: (lista) => this.pessoas.set(lista) });
    this.carregar();
  }

  carregar(): void {
    this.cartaoService.listarContas().subscribe({
      next: (lista) => this.contas.set(lista),
      error: () => this.erro.set('Não consegui carregar as contas.'),
    });
    this.cartaoService.listarCartoes().subscribe({
      next: (lista) => this.cartoes.set(lista),
      error: () => this.erro.set('Não consegui carregar os cartões.'),
    });
  }

  // ======================================================= conta

  editarConta(c: Conta): void {
    this.cartaoEditando.set(null);
    // A API manda o NOME do dono; achamos o id na lista de pessoas
    const dono = this.pessoas().find((p) => p.nome === c.donoPadrao);
    this.formConta = { banco: c.banco, nome: c.nome, donoPadraoId: dono?.id ?? null, ativa: c.ativa };
    this.contaEditando.set(c);
    this.erro.set(null);
  }

  salvarConta(): void {
    const c = this.contaEditando();
    if (!c) return;
    if (!this.formConta.banco.trim() || !this.formConta.nome.trim()) {
      this.erro.set('Banco e nome são obrigatórios.');
      return;
    }
    this.salvando.set(true);
    this.cartaoService.atualizarConta(c.id, this.formConta).subscribe({
      next: () => this.salvou(`Conta ${this.formConta.nome} salva.`),
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  // ======================================================= cartão

  editarCartao(c: Cartao): void {
    this.contaEditando.set(null);
    this.formCartao = {
      apelido: c.apelido,
      tipo: c.tipo,
      cor: c.cor ?? '#9aa3b2',
      modoDono: c.modoDono,
      donoPadraoId: c.donoPadrao?.id ?? null,
      candidatosIds: c.candidatos.map((p) => p.id),
    };
    this.cartaoEditando.set(c);
    this.erro.set(null);
  }

  /** Marca/desmarca uma pessoa como candidata (cartão compartilhado) */
  alternarCandidato(pessoaId: number): void {
    const ids = this.formCartao.candidatosIds;
    this.formCartao.candidatosIds = ids.includes(pessoaId) ? ids.filter((id) => id !== pessoaId) : [...ids, pessoaId];
  }

  salvarCartao(): void {
    const c = this.cartaoEditando();
    if (!c) return;
    if (this.formCartao.modoDono === 'FIXO' && !this.formCartao.donoPadraoId) {
      this.erro.set('No modo FIXO, escolha o dono do cartão.');
      return;
    }
    this.salvando.set(true);
    const pedido: PedidoCartao = { ...this.formCartao, apelido: this.formCartao.apelido?.trim() || null };
    this.cartaoService.configurarCartao(c.id, pedido).subscribe({
      next: () => this.salvou(`Cartão ${c.ultimosDigitos} salvo.`),
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  // ======================================================= apoio

  cancelar(): void {
    this.contaEditando.set(null);
    this.cartaoEditando.set(null);
  }

  private salvou(texto: string): void {
    this.salvando.set(false);
    this.cancelar();
    this.mensagem.set(texto);
    setTimeout(() => this.mensagem() === texto && this.mensagem.set(null), 4000);
    this.carregar();
  }

  private falhou(falha: HttpErrorResponse): void {
    this.salvando.set(false);
    this.erro.set(falha.error?.mensagem ?? 'Não consegui salvar.');
  }

  nomesCandidatos(c: Cartao): string {
    return c.candidatos.map((p) => p.nome).join(', ');
  }
}
