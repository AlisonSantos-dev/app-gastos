/*
 * As regras da senha, iguais às do backend (SenhaForte), para avisar
 * ANTES de enviar. O backend confere de novo: isto aqui é só conforto.
 */
export function senhaFraca(senha: string): string | null {
  if (senha.length < 8) return 'A senha precisa ter pelo menos 8 caracteres.';
  if (senha.length > 72) return 'A senha pode ter no máximo 72 caracteres.';
  // \p{L} = qualquer letra (inclusive com acento), como o Character.isLetter do Java
  if (!/\p{L}/u.test(senha) || !/\d/.test(senha)) return 'A senha precisa ter letras e números.';
  return null;
}
