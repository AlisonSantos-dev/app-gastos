/*
 * DASHBOARD: a visão de gestão dos gastos no cartão.
 *
 * Uma tela só, com dois jeitos de ver (quem decide é a permissão do perfil):
 *   - COM "ver dados da família" (DADOS_FAMILIA_VER, ex.: Administrador): os dados ao
 *     vivo (inclusive a fatura aberta), de todo mundo ou de uma pessoa (o filtro "Pessoa");
 *   - SEM ela (ex.: Membro): só a parte da própria pessoa, dos meses já publicados.
 *     Quem garante isso é o backend (a rota /api/eu/...), pelo token.
 *
 * Os números seguem o mesmo critério do Fechamento: compras do cartão pelo
 * mês da FATURA, com as divisões repartidas por pessoa.
 *
 * As contas (somas, comparações) vêm prontas do backend. Aqui só tem o que
 * é da TELA: o que mostrar, em que ordem, e o texto de cada número.
 */
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { CurrencyPipe, NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';
import { AreaMembroService } from '../../servicos/area-membro.service';
import { DashboardService } from '../../servicos/dashboard.service';
import { PessoaService } from '../../servicos/pessoa.service';
import { competenciaAtual, deslocar, rotulo, rotuloCurto } from '../../shared/competencia';
import { GraficoColunas, PontoColuna } from '../../shared/componentes/grafico-colunas/grafico-colunas';
import { SeletorMes } from '../../shared/componentes/seletor-mes/seletor-mes';
import { Dashboard, Pessoa, ValorCategoria, ValorMes } from '../../shared/modelos';

/** Quantas categorias aparecem; o resto vira "Outras" */
const MAX_CATEGORIAS = 8;

/** O nome que o backend dá às compras sem categoria */
const SEM_CATEGORIA = 'Sem categoria';

/** Uma linha das barras horizontais (categorias, pessoas, cartões) */
interface LinhaBarra {
  chave: string;
  nome: string;
  detalhe?: string;
  cor?: string | null;
  valor: number;
  largura: number;       // de 0 a 100: o tamanho da barra
  variacao?: Variacao | null;
}

/** A comparação com o mês anterior */
interface Variacao {
  sobe: boolean;
  texto: string;         // ex.: "12%" ou "novo"
}

@Component({
  selector: 'app-dashboard-page',
  imports: [CurrencyPipe, NgTemplateOutlet, RouterLink, SeletorMes, GraficoColunas],
  templateUrl: './dashboard-page.html',
  styleUrl: './dashboard-page.scss',
})
export class DashboardPage {
  protected readonly auth = inject(AuthService);
  private readonly dashboardService = inject(DashboardService);
  private readonly pessoaService = inject(PessoaService);
  private readonly areaMembroService = inject(AreaMembroService);

  /** O admin começa no mês da próxima fatura (as compras de agora); o membro, no último mês publicado */
  readonly competencia = signal(deslocar(competenciaAtual(), 1));
  /** O filtro do admin: null = todo mundo */
  readonly pessoaId = signal<number | null>(null);

  readonly pessoas = signal<Pessoa[]>([]);
  readonly dados = signal<Dashboard | null>(null);
  readonly carregando = signal(false);
  readonly erro = signal<string | null>(null);
  /** Membro sem nenhum mês publicado ainda */
  readonly semMesesPublicados = signal(false);
  /** O membro só busca depois de saber qual é o último mês publicado */
  private readonly pronto = signal(this.auth.pode('DADOS_FAMILIA_VER'));

  // ------------------------------------------------------------------ os números do topo

  readonly mesAnteriorTexto = computed(() => rotuloCurto(deslocar(this.competencia(), -1)));

  readonly variacaoTotal = computed(() => {
    const d = this.dados();
    return d ? variacao(d.total, d.totalMesAnterior) : null;
  });

  /** O que já está na próxima fatura (o primeiro mês do comprometido) */
  readonly proximaFatura = computed(() => this.dados()?.comprometido[0] ?? null);

  readonly vazio = computed(() => {
    const d = this.dados();
    return !!d && d.total === 0 && d.totalComprometido === 0 && d.parceladas.length === 0;
  });

  // ------------------------------------------------------------------ os gráficos

  readonly evolucao = computed(() => pontos(this.dados()?.evolucao ?? []));
  readonly comprometido = computed(() => pontos(this.dados()?.comprometido ?? []));

  readonly categorias = computed(() => linhasCategorias(this.dados()?.categorias ?? []));

  readonly porPessoa = computed<LinhaBarra[]>(() => {
    const lista = this.dados()?.porPessoa ?? [];
    const maximo = Math.max(0, ...lista.map((p) => p.total));
    return lista.map((p) => ({
      chave: String(p.pessoaId),
      nome: p.nome,
      cor: p.cor,
      valor: p.total,
      largura: largura(p.total, maximo),
    }));
  });

  readonly porCartao = computed<LinhaBarra[]>(() => {
    const lista = this.dados()?.porCartao ?? [];
    const maximo = Math.max(0, ...lista.map((c) => c.total));
    return lista.map((c) => ({
      chave: `${c.contaId}-${c.cartao}`,
      nome: c.conta ?? 'Outros',
      detalhe: c.cartao ? `final ${c.cartao}` : 'sem cartão',
      valor: c.total,
      largura: largura(c.total, maximo),
    }));
  });

  /** "Por pessoa" só faz sentido para quem vê a família toda, olhando todo mundo */
  readonly mostrarPessoas = computed(() => this.auth.pode('DADOS_FAMILIA_VER') && this.pessoaId() === null && this.porPessoa().length > 0);

  constructor() {
    if (this.auth.pode('DADOS_FAMILIA_VER')) {
      this.pessoaService.listar().subscribe({ next: (lista) => this.pessoas.set(lista) });
    } else {
      // Quem não vê a família abre no último mês publicado (o primeiro da lista, que vem do mais novo)
      this.areaMembroService.meses().subscribe({
        next: (meses) => {
          if (meses.length === 0) {
            this.semMesesPublicados.set(true);
            return;
          }
          this.competencia.set(meses[0].competencia);
          this.pronto.set(true);
        },
        error: () => this.pronto.set(true),
      });
    }

    // Mudou o mês ou a pessoa? Busca de novo.
    effect(() => {
      const competencia = this.competencia();
      const pessoaId = this.pessoaId();
      if (this.pronto()) {
        untracked(() => this.carregar(competencia, pessoaId));
      }
    });
  }

  carregar(competencia: string, pessoaId: number | null): void {
    this.carregando.set(true);
    this.erro.set(null);
    const pedido = this.auth.pode('DADOS_FAMILIA_VER')
      ? this.dashboardService.doAdmin(competencia, pessoaId)
      : this.dashboardService.doMembro(competencia);
    pedido.subscribe({
      next: (d) => {
        this.dados.set(d);
        this.carregando.set(false);
      },
      error: (falha) => {
        this.carregando.set(false);
        this.erro.set(falha.error?.mensagem ?? 'Não consegui carregar o dashboard.');
      },
    });
  }

  escolherPessoa(valor: string): void {
    this.pessoaId.set(valor ? Number(valor) : null);
  }

  // Para o template
  protected readonly rotulo = rotulo;
  protected readonly rotuloCurto = rotuloCurto;

  /**
   * O clique numa categoria (só o admin): abre o "Cartão de crédito" já
   * filtrado pelo mês, pela categoria e, se tiver, pela pessoa.
   * "Outras" junta várias categorias, então não tem link.
   */
  linkCategoria(l: LinhaBarra): Record<string, string> | null {
    if (!this.auth.pode('DADOS_FAMILIA_VER') || l.chave === '__outras') {
      return null;
    }
    const params: Record<string, string> = { mes: this.competencia() };
    if (l.chave === SEM_CATEGORIA) {
      params['semCategoria'] = 'true';
    } else {
      params['categoria'] = l.chave;
    }
    const pessoa = this.pessoaId();
    if (pessoa !== null) {
      params['pessoa'] = String(pessoa);
    }
    return params;
  }

  progresso(atual: number, total: number): number {
    return total > 0 ? (atual / total) * 100 : 0;
  }
}

// ---------------------------------------------------------------- funções de apoio (sem estado)

function pontos(meses: ValorMes[]): PontoColuna[] {
  return meses.map((m, i) => ({
    chave: m.competencia,
    // O ano aparece no primeiro mês e em todo janeiro
    rotulo: rotuloCurto(m.competencia, i === 0 || m.competencia.endsWith('-01')),
    titulo: rotulo(m.competencia),
    valor: m.total,
  }));
}

function linhasCategorias(categorias: ValorCategoria[]): LinhaBarra[] {
  const principais = categorias.slice(0, MAX_CATEGORIAS);
  const resto = categorias.slice(MAX_CATEGORIAS);
  const linhas = principais.map((c) => ({
    chave: c.categoria,
    nome: c.categoria,
    detalhe: c.quantidade === 1 ? '1 compra' : `${c.quantidade} compras`,
    valor: c.total,
    variacao: variacao(c.total, c.totalMesAnterior),
    largura: 0,
  }));
  if (resto.length > 0) {
    const total = resto.reduce((soma, c) => soma + c.total, 0);
    const anterior = resto.reduce((soma, c) => soma + c.totalMesAnterior, 0);
    linhas.push({
      chave: '__outras',
      nome: `Outras (${resto.length})`,
      detalhe: resto.map((c) => c.categoria).join(', '),
      valor: total,
      variacao: variacao(total, anterior),
      largura: 0,
    });
  }
  const maximo = Math.max(0, ...linhas.map((l) => l.valor));
  return linhas.map((l) => ({ ...l, largura: largura(l.valor, maximo) }));
}

function largura(valor: number, maximo: number): number {
  return maximo > 0 ? Math.max(0, (valor / maximo) * 100) : 0;
}

/** "12%" para cima ou para baixo; "novo" quando o mês anterior era zero */
function variacao(atual: number, anterior: number): Variacao | null {
  if (anterior === 0 && atual === 0) {
    return null;
  }
  if (anterior <= 0) {
    return { sobe: true, texto: 'novo' };
  }
  const pct = Math.round(((atual - anterior) / anterior) * 100);
  if (pct === 0) {
    return null;
  }
  return { sobe: pct > 0, texto: `${Math.abs(pct)}%` };
}
