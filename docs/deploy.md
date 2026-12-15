# Deploy e operação (produção)

Como o app roda na VPS, como atualizar, e como funcionam o backup e a restauração.
Os nomes reais (domínio, IP) ficam **só** no `.env` da VPS e no `~/.ssh/config` do PC, nunca aqui.

## Como está montado

```
internet ──443/80──► Caddy (https + Angular) ──/api──► backend (Spring) ──► postgres
                     app-gastos-prod-caddy           app-gastos-prod-backend   app-gastos-prod-postgres
```

- Tudo sobe com `docker-compose.prod.yml` (projeto `app-gastos-prod`).
- Só o Caddy publica portas (80 e 443). O banco não tem porta publicada.
- O Caddy tira e renova sozinho o certificado do Let's Encrypt para o `DOMINIO` do `.env`.
- O sync automático com a Pluggy roda **na VPS** (06:30 e 18:30, horário de Brasília).
  No `.env` do PC de desenvolvimento, fica `SYNC_AUTOMATICA=false`.

## Servidor

- Ubuntu 24.04 com Docker. Acesso só por **chave SSH**, com o usuário comum (no grupo `sudo` e `docker`).
- `root` não entra por SSH e senha não é aceita: `/etc/ssh/sshd_config.d/00-app-gastos.conf`
  ```
  PasswordAuthentication no
  KbdInteractiveAuthentication no
  PermitRootLogin no
  ```
- Firewall (`ufw`): só OpenSSH, 80/tcp e 443 (tcp e udp, para o HTTP/3).
- `fail2ban` bane por um tempo quem erra o login várias vezes.
- No PC, o `~/.ssh/config` tem o apelido `vps-gastos` e a chave fica destrancada no `ssh-agent`.

## Primeiro deploy (resumo)

1. Na VPS: `git clone https://github.com/AlisonSantos-dev/app-gastos.git` e `cd app-gastos`.
2. Do PC: `scp .env vps-gastos:app-gastos/.env`. Na VPS: `chmod 600 .env` e ajustar
   `DB_PASSWORD`, `JWT_SECRET` (novos, gerados com `openssl rand`), `APP_URL`, `DOMINIO` e `CORS_ORIGENS`.
3. `docker compose -f docker-compose.prod.yml build`
4. Levar os dados (se houver): `up -d postgres`, `pg_restore` (ver "Restaurar" abaixo) **antes** do backend subir.
5. `docker compose -f docker-compose.prod.yml up -d`

## Atualizar o app (nova versão)

O caminho normal é pelo **GitHub Actions**:

1. O PR passa no **CI** (testes do backend, build do Angular e validação do Caddyfile) e é mergeado na `main`.
2. Quando quiser publicar: GitHub → **Actions** → **Deploy** → **Run workflow** (branch `main`).
3. O workflow roda o CI de novo e, se passar, entra na VPS e executa `git pull` + `scripts/deploy.sh`:
   backup na hora → `up -d --build` → espera o backend ficar `healthy` → limpa imagens antigas.
4. No fim, ele confere se o site responde por https.

O merge **não** publica sozinho: você escolhe a hora (por exemplo, nunca no meio do fechamento do mês).
O Flyway aplica as migrations novas quando o backend sobe.

Na mão, pela VPS (dá no mesmo):

```bash
cd ~/app-gastos && git pull --ff-only && bash scripts/deploy.sh
```

**Voltar uma versão:** o jeito seguro é desfazer pelo git (um PR com `git revert` do que deu problema)
e rodar o Deploy de novo. Se uma migration já rodou, o banco não volta sozinho: aí é caso de restaurar
o backup que o próprio deploy fez antes de publicar (ver "Restaurar").

### A chave de deploy

O GitHub entra na VPS com uma chave **só dele** (sem passphrase, guardada nos *Secrets* do repositório).
No `~/.ssh/authorized_keys` da VPS, essa chave está presa a um único comando:

```
command="cd /home/<usuario>/app-gastos && git pull --ff-only && bash scripts/deploy.sh",restrict ssh-ed25519 AAAA... github-actions-deploy
```

- `command="..."`: seja lá o que o cliente peça, o SSH só roda isso.
- `restrict`: sem terminal, sem túnel, sem cópia de arquivo.

Se a chave vazar, o máximo que ela faz é publicar a `main` (que já é pública). Para trocar: gerar outra,
atualizar o secret `VPS_SSH_KEY` e a linha do `authorized_keys`.

Secrets do repositório (Settings → Secrets and variables → Actions): `VPS_HOST`, `VPS_USER`,
`VPS_SSH_KEY` e `VPS_KNOWN_HOSTS` (saída de `ssh-keyscan -t ed25519 <VPS>`).

## Comandos do dia a dia

```bash
docker compose -f docker-compose.prod.yml ps                 # estado dos containers
docker compose -f docker-compose.prod.yml logs -f backend    # log do backend ao vivo (Ctrl+C sai)
docker compose -f docker-compose.prod.yml logs caddy         # log do Caddy (certificado)
docker compose -f docker-compose.prod.yml restart backend    # reinicia só o backend
```

Mudou o `.env`? `docker compose -f docker-compose.prod.yml up -d` recria o que precisa.
Trocar a `DB_PASSWORD` também exige trocar a senha **dentro** do Postgres (`\password appgastos` no `psql`),
porque o banco guarda a senha de quando foi criado.

## Backup

Três camadas:

| Onde | Quando | Guarda |
|---|---|---|
| VPS, em `~/backups` (`scripts/backup.sh`, pelo cron) | todo dia, 03:15 (Brasília) | 14 dias |
| PC, em `%USERPROFILE%\Backups\app-gastos` (`scripts/baixar-backups.ps1`) | todo dia, se o PC estiver ligado | os 30 mais recentes |
| Backup semanal da Hostinger (a VPS inteira) | semanal | o que o plano oferece |

O cron da VPS usa o horário do servidor, que é **UTC**: `15 6 * * *` é 03:15 em Brasília.

```bash
crontab -l                    # ver o agendamento
tail ~/backups/backup.log     # ver as últimas execuções
ls -lh ~/backups              # ver os arquivos
```

Os `.dump` têm **todos** os dados: nunca vão para o git (`*.dump` está no `.gitignore`) nem para o chat.

## Testar um backup (de vez em quando)

Backup que nunca foi restaurado não é backup. Este teste restaura o mais recente num banco
**temporário**, compara e apaga, sem tocar no banco de verdade:

```bash
ULTIMO=$(ls -t ~/backups/app-gastos_*.dump | head -1)
docker exec app-gastos-prod-postgres createdb -U appgastos teste_restore
docker exec -i app-gastos-prod-postgres pg_restore -U appgastos -d teste_restore --no-owner < "$ULTIMO"
docker exec app-gastos-prod-postgres psql -U appgastos -d teste_restore -c "select count(*) from transacao"
docker exec app-gastos-prod-postgres psql -U appgastos -d appgastos -c "select count(*) from transacao"
docker exec app-gastos-prod-postgres dropdb -U appgastos teste_restore
```

Os dois `count` devem bater (ou o de produção ser um pouco maior, se houve sync depois do backup).

## Restaurar (desastre)

Para voltar o banco de produção a um backup. **Apaga os dados atuais.**

```bash
docker compose -f docker-compose.prod.yml stop backend
docker exec app-gastos-prod-postgres dropdb -U appgastos appgastos
docker exec app-gastos-prod-postgres createdb -U appgastos appgastos
docker exec -i app-gastos-prod-postgres pg_restore -U appgastos -d appgastos --no-owner < ~/backups/ARQUIVO.dump
docker compose -f docker-compose.prod.yml start backend
```

Numa VPS nova: fazer o "Primeiro deploy" e, no passo 4, restaurar o `.dump` copiado do PC
(`scp` para a VPS + `docker cp` + `pg_restore`).
