-- Remove a coluna antiga usuario.perfil (enum ADMIN/MEMBRO).
--
-- A V19 trocou o enum por perfis de acesso configuráveis (usuario.perfil_acesso_id) e deixou
-- esta coluna sem uso, sem NOT NULL e sem a constraint de valores (padrão "expandir e contrair":
-- primeiro a versão nova convive com a coluna velha, depois a coluna sai). A V19 já está em
-- produção há alguns dias, o código não lê nem grava mais a coluna, então ela pode sair.
--
-- Se existir algum índice sobre a coluna, o DROP COLUMN remove junto.
ALTER TABLE usuario DROP COLUMN perfil;
