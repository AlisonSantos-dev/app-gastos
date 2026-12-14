/*
 * CADASTRO DE DIVISÕES SALVAS: os "moldes" de divisão que você reusa.
 *
 *   - IGUAL: o valor é dividido igualmente entre as pessoas (ex.: Spotify Família).
 *   - PERCENTUAL: cada pessoa tem a sua % (ex.: Pais 50/50). Tem que somar 100.
 *
 * Os moldes aparecem no editor de transações, nas regras e nas contas fixas.
 */
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { DivisaoSalvaService } from '../../../servicos/divisao-salva.service';
import { PessoaService } from '../../../servicos/pessoa.service';
import { DivisaoSalva, PedidoDivisaoSalva, Pessoa } from '../../../shared/modelos';

/** Uma linha do formulário: uma por pessoa */
interface LinhaParte {
  pessoaId: number;
  nome: string;
  marcada: boolean;
  percentual: number | null;
}

@Component({
  selector: 'app-divisoes-cadastro',
  imports: [FormsModule],
  templateUrl: './divisoes-cadastro.html',
})
export class DivisoesCadastro {
  private readonly divisaoSalvaService = inject(DivisaoSalvaService);
  private readonly pessoaService = inject(PessoaService);

  readonly divisoes = signal<DivisaoSalva[]>([]);
  readonly pessoas = signal<Pessoa[]>([]);
  readonly mostrarInativas = signal(false);
  readonly erro = signal<string | null>(null);
  readonly mensagem = signal<string | null>(null);
  readonly salvando = signal(false);

  readonly editandoId = signal<number | null>(null);
  nome = '';
  modo: 'IGUAL' | 'PERCENTUAL' = 'IGUAL';
  linhas: LinhaParte[] = [];

  constructor() {
    this.pessoaService.listar().subscribe({ next: (l) => this.pessoas.set(l) });
    this.carregar();
  }

  carregar(): void {
    this.divisaoSalvaService.listar(this.mostrarInativas()).subscribe({
      next: (l) => this.divisoes.set(l),
      error: () => this.erro.set('Não consegui carregar as divisões.'),
    });
  }

  alternarInativas(): void {
    this.mostrarInativas.update((v) => !v);
    this.carregar();
  }

  nova(): void {
    this.abrirFormulario(0, '', 'IGUAL', []);
  }

  editar(d: DivisaoSalva): void {
    this.abrirFormulario(d.id, d.nome, d.modo === 'PERCENTUAL' ? 'PERCENTUAL' : 'IGUAL', d.partes);
  }

  private abrirFormulario(id: number, nome: string, modo: 'IGUAL' | 'PERCENTUAL', partes: DivisaoSalva['partes']): void {
    this.nome = nome;
    this.modo = modo;
    this.linhas = this.pessoas().map((p) => {
      const parte = partes.find((x) => x.pessoaId === p.id);
      return { pessoaId: p.id, nome: p.nome, marcada: !!parte, percentual: parte?.percentual ?? null };
    });
    this.editandoId.set(id);
    this.erro.set(null);
  }

  cancelar(): void {
    this.editandoId.set(null);
  }

  /** Soma das % marcadas (para mostrar "faltam X%") */
  somaPercentual(): number {
    const soma = this.linhas.filter((l) => l.marcada).reduce((s, l) => s + (l.percentual ?? 0), 0);
    return Math.round(soma * 100) / 100;
  }

  salvar(): void {
    const marcadas = this.linhas.filter((l) => l.marcada);
    if (!this.nome.trim()) {
      this.erro.set('Informe o nome.');
      return;
    }
    if (marcadas.length < 2) {
      this.erro.set('Marque pelo menos 2 pessoas.');
      return;
    }
    if (this.modo === 'PERCENTUAL' && this.somaPercentual() !== 100) {
      this.erro.set(`As porcentagens precisam somar 100 (hoje somam ${this.somaPercentual()}).`);
      return;
    }
    const pedido: PedidoDivisaoSalva = {
      nome: this.nome.trim(),
      modo: this.modo,
      partes: marcadas.map((l) => ({
        pessoaId: l.pessoaId,
        ...(this.modo === 'PERCENTUAL' ? { percentual: l.percentual ?? 0 } : {}),
      })),
    };
    const id = this.editandoId();
    const chamada = id ? this.divisaoSalvaService.atualizar(id, pedido) : this.divisaoSalvaService.criar(pedido);
    this.salvando.set(true);
    chamada.subscribe({
      next: (d) => {
        this.salvando.set(false);
        this.editandoId.set(null);
        this.mostrar(`${d.nome} salva.`);
        this.carregar();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  desativar(d: DivisaoSalva): void {
    if (!confirm(`Desativar a divisão "${d.nome}"? As compras já divididas continuam como estão.`)) return;
    this.divisaoSalvaService.desativar(d.id).subscribe({
      next: () => {
        this.mostrar(`${d.nome} desativada.`);
        this.carregar();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  resumoPartes(d: DivisaoSalva): string {
    return d.partes.map((p) => (d.modo === 'PERCENTUAL' ? `${p.pessoa} ${p.percentual}%` : p.pessoa)).join(' · ');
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
