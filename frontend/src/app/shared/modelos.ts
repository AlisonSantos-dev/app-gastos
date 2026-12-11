/*
 * OS FORMATOS DOS DADOS que vêm da API.
 *
 * Cada interface aqui é o "espelho" de um record do backend.
 * Os nomes dos campos são IGUAIS aos do Java, porque o JSON chega com eles.
 * Valores em dinheiro (BigDecimal no Java) chegam como number.
 * Datas chegam como texto: "2026-12-09" ou "2026-11-28T14:30:00Z".
 */

// ---------------------------------------------------------------- comuns

/** PaginaResponse<T> do backend: uma "página" de uma lista grande */
export interface Pagina<T> {
  conteudo: T[];
  pagina: number;          // começa em 0
  tamanho: number;
  totalElementos: number;
  totalPaginas: number;
}

/** PessoaResponse */
export interface Pessoa {
  id: number;
  nome: string;
  tipo: string;
  cor: string | null;      // ex.: "#60A5FA"
  nomeNoExtrato: string | null;
  ativo: boolean;
  titular: boolean;
}

/** Versão curta de uma pessoa (PessoaResumo, dentro do ItemCaixaResponse) */
export interface PessoaResumo {
  id: number;
  nome: string;
  cor: string | null;
}

// ---------------------------------------------------------------- caixa

export type MotivoPendencia = 'SEM_DONO' | 'SEM_LEGENDA';

/** ItemCaixaResponse: um gasto que precisa da sua revisão */
export interface ItemCaixa {
  id: number;
  data: string;
  descricao: string;
  descricaoBanco: string;
  valor: number;
  conta: string;
  cartao: string | null;           // últimos 4 dígitos
  parcela: string | null;          // ex.: "2/12"
  categoria: string | null;
  motivos: MotivoPendencia[];
  pessoa: PessoaResumo | null;     // o dono atual
  origemPessoa: string | null;     // CARTAO, REGRA, MANUAL...
  candidatos: PessoaResumo[];      // em cartão compartilhado: quem costuma usar
  sugestao: PessoaResumo | null;   // em cartão compartilhado: o dono padrão
}

/** ResumoCaixaResponse */
export interface ResumoCaixa {
  total: number;
  semDono: number;
  semLegenda: number;
}

/** ResultadoConfirmacao */
export interface ResultadoConfirmacao {
  confirmadas: number;
  avisos: string[];
}

// ---------------------------------------------------------------- fechamento

/** TotalPessoa */
export interface TotalPessoa {
  pessoaId: number | null;
  pessoa: string;
  cor: string | null;
  total: number;
  cartoes: number;
  contaCorrente: number;
  contasFixas: number;
  itens: number;
}

/** ConferenciaFatura: a soma do app bate com a fatura do banco? */
export interface ConferenciaFatura {
  faturaId: number;
  cartao: string;
  vencimento: string;
  totalOficial: number;
  somaApp: number;
  diferenca: number;
  bate: boolean;
}

/** Alerta */
export interface Alerta {
  tipo: 'SEM_DONO' | 'CONTA_SEM_VALOR' | 'CONTA_PENDENTE' | 'FATURA_NAO_BATE' | 'FATURA_AUSENTE';
  mensagem: string;
  bloqueante: boolean;
}

/** FechamentoResponse: o resumo de um mês */
export interface Fechamento {
  competencia: string;            // "2026-12"
  status: string;                 // PREVIA ou PUBLICADO
  publicadoEm: string | null;
  totalGeral: number;
  pessoas: TotalPessoa[];
  semDono: TotalPessoa | null;
  conferencia: ConferenciaFatura[];
  alertas: Alerta[];
}

// ---------------------------------------------------------------- transações (Etapa 24)

/** Uma parte de uma compra dividida (ParteDivisaoResponse) */
export interface ParteDivisao {
  pessoaId: number;
  pessoa: string;
  valor: number;
  percentual: number | null;
}

/** TransacaoResponse: um lançamento completo */
export interface Transacao {
  id: number;
  data: string;
  descricao: string;               // o nome que aparece (o seu, o da regra ou o do banco)
  descricaoBanco: string;          // como veio do banco
  origemDescricao: string;         // BANCO, REGRA ou MANUAL
  valor: number;
  status: string;
  tipoLancamento: string;          // COMPRA, ESTORNO, TARIFA, PAGAMENTO_FATURA...
  contaNosGastos: boolean;
  pessoa: string | null;           // nome do dono
  origemPessoa: string | null;     // CARTAO, CONTA, REGRA, MANUAL, DIVISAO
  divisao: ParteDivisao[];         // vazio = não dividida
  categoria: string | null;
  categoriaManual: boolean;
  origemClassificacao: string | null;
  regraId: number | null;
  conta: string;
  cartao: string | null;
  parcela: string | null;
  faturaVencimento: string | null;
  categoriaPluggy: string | null;
  estabelecimento: string | null;
  observacao: string | null;
}

/** Os filtros da lista de transações (viram ?texto=...&de=... na URL da API) */
export interface FiltroTransacoes {
  texto?: string;
  de?: string;        // "2026-11-01"
  ate?: string;
  cartao?: string;    // últimos 4 dígitos
  somenteGastos?: boolean;
}

/**
 * EdicaoTransacaoRequest: só os campos que você quer mudar.
 * O "?" quer dizer "opcional": campo que não vai no JSON não é alterado.
 */
export interface EdicaoTransacao {
  descricao?: string;
  restaurarDescricao?: boolean;
  categoria?: string;
  restaurarCategoria?: boolean;
  pessoaId?: number;
  restaurarPessoa?: boolean;
  contaNosGastos?: boolean;
  observacao?: string;
  propagarParcelas?: boolean;
}

/** EdicaoTransacaoResponse e DivisaoResponse: quantas mudaram (contando parcelas) */
export interface ResultadoEdicao {
  quantidade: number;
  transacoes: Transacao[];
}

export type ModoDivisao = 'IGUAL' | 'VALOR' | 'PERCENTUAL';

/** DivisaoRequest */
export interface PedidoDivisao {
  modo: ModoDivisao;
  partes: { pessoaId: number; valor?: number; percentual?: number }[];
  propagarParcelas: boolean;
}

/** DivisaoSalvaResponse: um "molde" de divisão (ex.: Pais 50/50) */
export interface DivisaoSalva {
  id: number;
  nome: string;
  modo: string;
  ativa: boolean;
  partes: { pessoaId: number; pessoa: string; percentual: number }[];
}

/** RegraRequest (só os campos que usamos aqui) */
export interface PedidoRegra {
  tipoChave: 'DESCRICAO_CONTEM' | 'DESCRICAO_IGUAL';
  valorChave: string;
  cartaoFinal?: string;
  descricao?: string;
  categoria?: string;
  pessoaId?: number;
}

/** RegraResponse (só os campos que usamos aqui) */
export interface Regra {
  id: number;
  valorChave: string;
  descricao: string | null;
  pessoa: string | null;
  usos: number;   // em quantas compras a regra já foi aplicada
}
