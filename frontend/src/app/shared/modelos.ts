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

export type MotivoPendencia = 'SEM_DONO' | 'SEM_LEGENDA' | 'REVISAO_MANUAL';

/** Uma parte da divisão de uma compra (ItemCaixaResponse.ParteResumo) */
export interface ParteCaixa {
  pessoa: PessoaResumo;
  valor: number;
  percentual: number;              // de 0 a 100
}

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
  partes: ParteCaixa[];            // compra dividida: uma parte por pessoa (pessoa fica null)
}

/** ResumoCaixaResponse */
export interface ResumoCaixa {
  total: number;
  semDono: number;
  semLegenda: number;
  revisaoManual: number;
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
  aberta: boolean;            // ainda não fechou: sem total do banco, compras chegando
  fechamento: string | null;  // quando ela fecha (ou fechou)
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
  movimento: 'DEBITO' | 'CREDITO'; // saída ou entrada (na conta corrente)
  status: string;
  tipoLancamento: string;          // COMPRA, ESTORNO, TARIFA, PAGAMENTO_FATURA...
  contaNosGastos: boolean;
  pessoaId: number | null;         // id do dono (Etapa 30)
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
  faturaAberta: boolean;           // a fatura ainda não fechou (prevista)
  categoriaPluggy: string | null;
  estabelecimento: string | null;
  observacao: string | null;
  revisada: boolean;               // já passou pelo Confirmar (saiu da caixa de entrada)
}

/** Os filtros da lista de transações (viram ?texto=...&de=... na URL da API) */
export interface FiltroTransacoes {
  texto?: string;
  de?: string;        // "2026-11-01"
  ate?: string;
  cartao?: string;    // últimos 4 dígitos
  somenteGastos?: boolean;
  pessoaId?: number | null; // dona da compra ou com uma parte na divisão
  contaId?: number | null;  // só de um cartão (a conta: Nubank, Santander...)
  tipoConta?: 'CARTAO_CREDITO' | 'CORRENTE'; // nunca os dois misturados
  competencia?: string;     // "2027-01": o mês da FATURA (vencimento), não o da compra
  categoria?: string | null; // só desta categoria (o clique no Dashboard)
  semCategoria?: boolean;    // só as que ainda não têm categoria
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

/** DestinoRequest: para quem vai a compra (um dono ou uma divisão) */
export interface DestinoSalvar {
  tipo: 'DONO' | 'DIVISAO';
  pessoaId?: number;
  modo?: ModoDivisao;
  partes?: { pessoaId: number; valor?: number; percentual?: number }[];
}

/** SalvarTransacaoRequest: o salvar único do editor (só o que mudou) */
export interface PedidoSalvar {
  descricao?: string;
  categoria?: string;      // texto vazio = volta para a categoria automática
  observacao?: string;
  contaNosGastos?: boolean;
  destino?: DestinoSalvar;
  propagarParcelas: boolean;
  confirmar: boolean;
}

/** SalvarTransacaoResponse */
export interface ResultadoSalvar extends ResultadoEdicao {
  confirmada: boolean;
}

/** SugestaoNomeResponse: um atalho do "Já usados antes" (a divisão sempre em percentual) */
export interface SugestaoNome {
  nome: string;
  categoria: string | null;
  usos: number;
  ultimaVez: string;
  destino: {
    tipo: 'DONO' | 'DIVISAO';
    pessoaId: number | null;
    pessoaNome: string | null;
    partes: { pessoaId: number; nome: string; percentual: number }[] | null;
  } | null;
}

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

/** Os tipos de chave de uma regra (TipoChave no backend), do mais forte para o mais fraco */
export type TipoChave = 'CNPJ' | 'MERCHANT' | 'DESCRICAO_IGUAL' | 'DESCRICAO_CONTEM' | 'MCC';

/** RegraRequest */
export interface PedidoRegra {
  tipoChave: TipoChave;
  valorChave: string;
  cartaoFinal?: string;
  descricao?: string;
  categoria?: string;
  pessoaId?: number;
  divisaoSalvaId?: number;
  prioridade?: number;
  vigenciaInicio?: string;
  vigenciaFim?: string;
}

/** RegraResponse (só os campos que usamos aqui) */
export interface Regra {
  id: number;
  valorChave: string;
  descricao: string | null;
  pessoa: string | null;
  usos: number;   // em quantas compras a regra já foi aplicada
}

// ---------------------------------------------------------------- fechamento e recebimentos (Etapa 25)

/** ItemFechamentoResponse: uma linha da conta de uma pessoa no mês */
export interface ItemFechamento {
  origem: 'CARTAO' | 'CONTA_CORRENTE' | 'CONTA_FIXA';
  data: string | null;
  descricao: string;
  detalhe: string | null;     // ex.: "cartão 4948 · 3/12"
  valor: number;              // a parte desta pessoa
  valorTotal: number | null;  // o valor inteiro da compra (quando dividida)
  dividida: boolean;
  transacaoId: number | null;
  contaFixaMesId: number | null;
}

/** RecebimentoResponse: um pagamento que alguém te fez */
export interface Recebimento {
  id: number;
  pessoaId: number;
  pessoa: string;
  competencia: string;
  valor: number;
  data: string | null;
  transacaoId: number | null;
  observacao: string | null;
}

export type SituacaoRecebimento = 'MES_NAO_PUBLICADO' | 'SEM_DEBITO' | 'PENDENTE' | 'PARCIAL' | 'QUITADO';

/** SaldoPessoaResponse: quanto a pessoa deve e quanto já pagou */
export interface SaldoPessoa {
  pessoaId: number;
  pessoa: string;
  cor: string | null;
  devido: number | null;      // null = mês ainda não publicado
  recebido: number;
  saldo: number | null;       // devido - recebido
  situacao: SituacaoRecebimento;
  recebimentos: Recebimento[];
}

/** PainelRecebimentosResponse */
export interface PainelRecebimentos {
  competencia: string;
  publicado: boolean;
  totalDevido: number | null;
  totalRecebido: number;
  aReceber: number | null;
  pessoas: SaldoPessoa[];
}

/** SugestaoRecebimentoResponse: um Pix que parece pagamento de alguém */
export interface SugestaoRecebimento {
  transacaoId: number;
  data: string;
  valor: number;
  nomeNoExtrato: string;
  conta: string;
  pessoaId: number;
  pessoa: string;
  competenciaSugerida: string;
}

/** RecebimentoRequest */
export interface PedidoRecebimento {
  pessoaId: number;
  competencia: string;        // "2026-12"
  valor?: number;
  data?: string;              // "2026-12-10"
  transacaoId?: number;
  observacao?: string;
}

// ---------------------------------------------------------------- cadastros (Etapa 26)

/** PessoaRequest */
export interface PedidoPessoa {
  nome: string;
  tipo: 'PESSOA' | 'GRUPO';
  cor: string | null;
  nomeNoExtrato: string | null;
  ativo: boolean;
  titular: boolean;
}

/** CartaoResponse */
export interface Cartao {
  id: number;
  contaId: number;
  conta: string;
  ultimosDigitos: string;
  apelido: string | null;
  tipo: 'FISICO' | 'VIRTUAL' | null;
  cor: string | null;
  modoDono: 'FIXO' | 'PERGUNTAR';
  status: string;
  donoPadrao: PessoaResumo | null;
  candidatos: PessoaResumo[];
}

/** CartaoRequest */
export interface PedidoCartao {
  apelido: string | null;
  tipo: 'FISICO' | 'VIRTUAL' | null;
  cor: string | null;
  modoDono: 'FIXO' | 'PERGUNTAR';
  donoPadraoId: number | null;
  candidatosIds: number[];
}

/** ContaResponse */
export interface Conta {
  id: number;
  banco: string;
  nome: string;
  tipo: string;
  ativa: boolean;
  donoPadrao: string | null;  // o nome
  cartoes: { id: number; ultimosDigitos: string; apelido: string | null; modoDono: string; dono: string | null }[];
}

/** ContaRequest */
export interface PedidoConta {
  banco: string;
  nome: string;
  donoPadraoId: number | null;
  ativa: boolean;
}

/** RegraResponse completo (para a tela de cadastro de regras) */
export interface RegraDetalhe {
  id: number;
  tipoChave: TipoChave;
  valorChave: string;
  cartaoFinal: string | null;
  descricao: string | null;
  categoria: string | null;
  pessoaId: number | null;
  pessoa: string | null;
  divisaoSalvaId: number | null;
  divisaoSalva: string | null;
  prioridade: number;
  vigenciaInicio: string | null;
  vigenciaFim: string | null;
  ativa: boolean;
  usos: number;
}

// ---------------------------------------------------------------- Etapa 27: sync e cadastros restantes

/** ResumoSincronizacao: o que o sync trouxe da Pluggy */
export interface ResumoSync {
  contasNovas: number;
  cartoesNovos: number;
  faturasNovas: number;
  faturasAtualizadas: number;
  transacoesNovas: number;
  transacoesExistentes: number;
  transacoesIgnoradas: number;
  pendentesSubstituidas: number;  // pendentes que voltaram confirmadas com outro id (edições mantidas)
  erros: string[];
  avisos: string[];               // avisos das conexões (ex.: "Santander: reconecte...")
  duracaoSegundos?: number;
}

/** UltimaSincronizacaoResponse: GET /api/sync/ultima */
export interface UltimaSync {
  ultima: {
    origem: 'MANUAL' | 'AGENDADA';
    inicio: string;
    fim: string;
    transacoesNovas: number;
    faturasNovas: number;
    pendentesSubstituidas: number;
    pendentesRemovidas: number;
    erros: string[];
    avisos: string[];
  } | null;
  automaticaLigada: boolean;
  proximaAgendada: string | null;
}

/** ContaFixaResponse: uma conta que vence todo mês (Copel, financiamento...) */
export interface ContaFixa {
  id: number;
  nome: string;
  grupo: string | null;          // ex.: "Nossa casa", "Casa dos pais"
  contaId: number | null;        // de qual conta bancária sai o pagamento
  conta: string | null;
  diaVencimento: number;
  valorEsperado: number | null;  // null = valor variável (Copel, água...)
  variavel: boolean;
  pessoaId: number | null;
  pessoa: string | null;
  divisaoSalvaId: number | null;
  divisaoSalva: string | null;
  chavePagamento: string | null; // texto que identifica o pagamento no extrato (ex.: SANEPAR)
  categoria: string | null;
  inicio: string;                // "2026-11"
  fim: string | null;
  ativa: boolean;
}

/** ContaFixaRequest */
export interface PedidoContaFixa {
  nome: string;
  grupo: string | null;
  contaId: number | null;
  diaVencimento: number;
  valorEsperado: number | null;
  pessoaId: number | null;
  divisaoSalvaId: number | null;
  chavePagamento: string | null;
  categoria: string | null;
  inicio: string;
  fim: string | null;
}

/** GrupoResponse: quem (além de você) pode ver as contas de um grupo */
export interface GrupoVisivel {
  grupo: string;
  contas: number;
  podemVer: { pessoaId: number; pessoa: string }[];
}

/** DivisaoSalvaRequest */
export interface PedidoDivisaoSalva {
  nome: string;
  modo: 'IGUAL' | 'PERCENTUAL';
  partes: { pessoaId: number; percentual?: number }[];
}

/** UsuarioRequest (criar um login) */
export interface PedidoUsuario {
  email: string;
  senha: string;                 // vazia = cria sem senha e manda o convite por e-mail
  perfilId: number | null;       // o perfil de acesso (um só por usuário)
  pessoaId: number | null;
}

// ---------------------------------------------------------------- Perfis de acesso (PR 1)

/** Uma permissão do catálogo (PermissaoResponse): ex.: CAIXA_VER */
export interface PermissaoCatalogo {
  codigo: string;
  acao: 'VER' | 'EDITAR' | 'ESPECIAL';
  rotulo: string;
  descricao: string;
}

/** Um grupo do catálogo: uma tela (ex.: Caixa) e as permissões dela */
export interface GrupoPermissoes {
  chave: string;
  rotulo: string;
  permissoes: PermissaoCatalogo[];
}

/** Uma linha da tabela de perfis (GET /api/perfis) */
export interface PerfilResumo {
  id: number;
  nome: string;
  qtdPermissoes: number;
  qtdUsuarios: number;
}

/** Um perfil com a lista de permissões (GET /api/perfis/{id}) */
export interface Perfil {
  id: number;
  nome: string;
  permissoes: string[];
  qtdUsuarios: number;
}

/** POST e PUT /api/perfis */
export interface PedidoPerfil {
  nome: string;
  permissoes: string[];
}

// ---------------------------------------------------------------- Etapa 27 (parte B): área do membro e contestações

/** MesDoMembroResponse: o resumo de um mês PUBLICADO, do ponto de vista do membro */
export interface MesDoMembro {
  competencia: string;
  publicadoEm: string;
  devido: number;
  recebido: number;
  saldo: number;
  situacao: SituacaoRecebimento;
}

/** DetalheMesMembroResponse */
export interface DetalheMesMembro {
  resumo: MesDoMembro;
  cartoes: number;
  contaCorrente: number;
  contasFixas: number;
  itens: ItemFechamento[];
  recebimentos: Recebimento[];
}

/** ContaFixaMesResponse: uma conta fixa num mês (das casas que o membro pode ver) */
export interface ContaFixaMes {
  id: number;
  contaFixaId: number;
  nome: string;
  grupo: string | null;
  competencia: string;
  vencimento: string;
  valorPrevisto: number | null;
  valorPago: number | null;
  valorEfetivo: number | null;
  dataPagamento: string | null;
  situacao: string;  // PAGA, PENDENTE, ATRASADA...
  transacaoId: number | null;
  observacao: string | null;
  partes: { pessoaId: number; pessoa: string; valor: number }[];
}

export type StatusContestacao = 'ABERTA' | 'ACEITA' | 'RECUSADA';

/** ContestacaoResponse: "essa compra não é minha" */
export interface Contestacao {
  id: number;
  pessoaId: number;
  pessoa: string;
  competencia: string;
  transacaoId: number;
  descricao: string;
  valor: number;
  motivo: string | null;
  status: StatusContestacao;
  resposta: string | null;
  criadoEm: string;
  resolvidoEm: string | null;
}

// ---------------------------------------------------------------- Etapa 29: convite e "esqueci minha senha"

/** ConviteResponse: POST /api/usuarios/{id}/convite */
export interface ConviteResposta {
  email: string;
  enviado: boolean;   // false = e-mail não configurado ou o servidor recusou
  link: string;       // o link, para copiar e mandar por outro caminho se precisar
  expiraEm: string;
  mensagem: string;
}

/** InfoLink: GET /api/auth/link-senha (o que a tela "Criar senha" mostra) */
export interface InfoLinkSenha {
  email: string;
  nome: string;
  tipo: 'CONVITE' | 'REDEFINICAO';
  expiraEm: string;
}

// ---------------------------------------------------------------- Etapa 36: dashboard

/**
 * DashboardResponse: GET /api/dashboard/{competencia}?pessoaId= (admin)
 * e GET /api/eu/dashboard/{competencia} (membro).
 * Compras do cartão, pelo mês da fatura (o mesmo critério do fechamento).
 */
export interface Dashboard {
  competencia: string;
  pessoaId: number | null;
  faturaAberta: boolean;         // alguma fatura do mês ainda recebe compras: total "até agora"
  total: number;
  totalMesAnterior: number;
  categorias: ValorCategoria[];
  evolucao: ValorMes[];          // os 12 meses até a competência
  porPessoa: ValorPessoa[];
  porCartao: ValorCartao[];
  comprometido: ValorMes[];      // os 12 meses seguintes
  totalComprometido: number;
  parceladas: CompraParcelada[];
}

export interface ValorCategoria {
  categoria: string;
  total: number;
  totalMesAnterior: number;
  quantidade: number;
}

export interface ValorMes {
  competencia: string;
  total: number;
}

export interface ValorPessoa {
  pessoaId: number | null;  // null = sem dono
  nome: string;
  cor: string | null;
  total: number;
}

export interface ValorCartao {
  contaId: number | null;
  conta: string | null;
  cartao: string | null;    // os 4 últimos dígitos
  total: number;
}

export interface CompraParcelada {
  descricao: string;
  pessoas: string;
  conta: string | null;
  cartao: string | null;
  parcelaAtual: number;     // 0 = começa depois do mês escolhido
  parcelaTotal: number;
  valorParcela: number;
  parcelasRestantes: number;
  restante: number;
  termina: string;          // "2027-08": o mês da fatura da última parcela
}
