/*
 * PERFIS DE ACESSO (aba da tela Acesso): o que cada tipo de usuário pode fazer.
 *
 * Um perfil é um NOME + uma lista de PERMISSÕES marcadas por tela:
 *   - "Ver" deixa a pessoa abrir a tela e consultar;
 *   - "Editar" deixa mexer (e exige "Ver": marcar Editar marca Ver, desmarcar Ver desmarca Editar);
 *   - as permissões ESPECIAIS são avulsas: administrar o acesso e ver os dados de toda a família.
 *
 * O catálogo de permissões vem do backend (GET /api/permissoes), então esta tela não
 * precisa mudar quando uma tela nova ganha permissão.
 *
 * As proteções ficam no backend (ex.: não dá para excluir um perfil com usuários, nem
 * deixar o app sem nenhum administrador). Aqui só mostramos a mensagem que ele devolver.
 */
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { AuthService } from '../../../core/auth/auth.service';
import { PerfilService } from '../../../servicos/perfil.service';
import { GrupoPermissoes, PerfilResumo } from '../../../shared/modelos';

@Component({
  selector: 'app-perfis-acesso',
  imports: [FormsModule],
  templateUrl: './perfis-acesso.html',
  styleUrl: './perfis-acesso.scss',
})
export class PerfisAcesso {
  private readonly perfilService = inject(PerfilService);
  private readonly auth = inject(AuthService);

  readonly perfis = signal<PerfilResumo[]>([]);
  readonly catalogo = signal<GrupoPermissoes[]>([]);
  readonly erro = signal<string | null>(null);
  readonly mensagem = signal<string | null>(null);
  readonly salvando = signal(false);

  /** O texto da busca (filtra pelo nome do perfil) */
  readonly busca = signal('');
  readonly perfisFiltrados = computed(() => {
    const termo = this.busca().trim().toLowerCase();
    return termo ? this.perfis().filter((p) => p.nome.toLowerCase().includes(termo)) : this.perfis();
  });

  /** Os grupos "normais" (uma tela, com Ver e/ou Editar) e os especiais (avulsos) */
  readonly telas = computed(() => this.catalogo().filter((g) => g.permissoes.every((p) => p.acao !== 'ESPECIAL')));
  readonly especiais = computed(() => this.catalogo().filter((g) => g.permissoes.some((p) => p.acao === 'ESPECIAL')));

  // ---------- o formulário (novo ou editar) ----------
  readonly formAberto = signal(false);
  readonly editandoId = signal<number | null>(null);
  nome = '';
  /** Os códigos marcados. Um signal de Set: cada mudança cria um Set novo, e a tela atualiza. */
  readonly marcadas = signal<ReadonlySet<string>>(new Set());

  constructor() {
    this.carregar();
    this.perfilService.catalogo().subscribe({
      next: (c) => this.catalogo.set(c),
      error: () => this.erro.set('Não consegui carregar a lista de permissões.'),
    });
  }

  carregar(): void {
    this.perfilService.listar().subscribe({
      next: (l) => this.perfis.set(l),
      error: () => this.erro.set('Não consegui carregar os perfis.'),
    });
  }

  // ======================================================= abrir o formulário

  novo(): void {
    this.erro.set(null);
    this.editandoId.set(null);
    this.nome = '';
    this.marcadas.set(new Set());
    this.formAberto.set(true);
  }

  editar(p: PerfilResumo): void {
    this.erro.set(null);
    this.perfilService.buscar(p.id).subscribe({
      next: (perfil) => {
        this.editandoId.set(perfil.id);
        this.nome = perfil.nome;
        this.marcadas.set(new Set(perfil.permissoes));
        this.formAberto.set(true);
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  fechar(): void {
    this.formAberto.set(false);
  }

  // ======================================================= marcar permissões

  estaMarcada(codigo: string): boolean {
    return this.marcadas().has(codigo);
  }

  /** O código da permissão de uma ação ("VER" ou "EDITAR") numa tela, se existir */
  codigoDa(grupo: GrupoPermissoes, acao: 'VER' | 'EDITAR'): string | null {
    return grupo.permissoes.find((p) => p.acao === acao)?.codigo ?? null;
  }

  /**
   * Marca ou desmarca uma permissão, mantendo a regra "Editar exige Ver":
   *   marcou Editar   -> marca Ver também;
   *   desmarcou Ver   -> desmarca Editar também.
   */
  alternar(grupo: GrupoPermissoes, codigo: string): void {
    const novas = new Set(this.marcadas());
    const ver = this.codigoDa(grupo, 'VER');
    const editar = this.codigoDa(grupo, 'EDITAR');

    if (novas.has(codigo)) {
      novas.delete(codigo);
      if (codigo === ver && editar) novas.delete(editar);
    } else {
      novas.add(codigo);
      if (codigo === editar && ver) novas.add(ver);
    }
    this.marcadas.set(novas);
  }

  // ======================================================= salvar e excluir

  salvar(): void {
    if (!this.nome.trim()) {
      this.erro.set('Informe o nome do perfil.');
      return;
    }
    const pedido = { nome: this.nome.trim(), permissoes: [...this.marcadas()] };
    const id = this.editandoId();
    this.salvando.set(true);
    this.erro.set(null);

    const chamada = id === null ? this.perfilService.criar(pedido) : this.perfilService.atualizar(id, pedido);
    chamada.subscribe({
      next: (perfil) => {
        this.salvando.set(false);
        this.formAberto.set(false);
        this.mostrar(id === null ? `Perfil "${perfil.nome}" criado.` : `Perfil "${perfil.nome}" salvo.`);
        this.carregar();
        // Pode ter mexido no perfil de quem está logado: o menu precisa acompanhar
        this.auth.atualizarPermissoes();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  excluir(p: PerfilResumo): void {
    if (!confirm(`Excluir o perfil "${p.nome}"?`)) return;
    this.erro.set(null);
    this.perfilService.excluir(p.id).subscribe({
      next: () => {
        this.mostrar(`Perfil "${p.nome}" excluído.`);
        this.carregar();
      },
      // Ex.: 422 "o perfil tem 2 usuários" ou "é o último administrador"
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  private falhou(falha: HttpErrorResponse): void {
    this.salvando.set(false);
    this.erro.set(falha.error?.mensagem ?? 'Não consegui concluir. Tente de novo.');
  }

  private mostrar(texto: string): void {
    this.mensagem.set(texto);
    setTimeout(() => this.mensagem() === texto && this.mensagem.set(null), 4000);
  }
}
