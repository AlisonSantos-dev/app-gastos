/*
 * OS FORMATOS dos dados que vão e voltam da API de login.
 *
 * "interface" no TypeScript é como um record do Java: só descreve os campos.
 * Os nomes são IGUAIS aos do backend (LoginRequest, LoginResponse, UsuarioResponse),
 * porque o JSON chega com esses nomes.
 */

/** O que mandamos no POST /api/auth/login */
export interface LoginRequest {
  email: string;
  senha: string;
}

/** Quem está logado (UsuarioResponse no backend) */
export interface Usuario {
  id: number;
  email: string;
  perfil: 'ADMIN' | 'MEMBRO'; // só pode ser um desses dois textos
  pessoaId: number | null;
  pessoa: string | null;      // o nome da pessoa ligada ao login (ex.: "Alison")
  ativo: boolean;
  ultimoAcesso: string | null;
}

/** O que volta do login (LoginResponse no backend) */
export interface LoginResponse {
  token: string;
  tipo: string;      // "Bearer"
  expiraEm: string;  // data e hora em que o token vence
  usuario: Usuario;
}

/** O corpo de erro padrão da API (ErroResponse no backend) */
export interface ErroApi {
  status: number;
  erro: string;
  mensagem: string;
}
