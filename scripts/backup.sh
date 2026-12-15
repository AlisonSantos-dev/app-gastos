#!/usr/bin/env bash
# Backup diário do banco de produção (roda na VPS, pelo cron).
#
# Gera um arquivo .dump (formato do pg_dump -Fc: compactado e restaurável
# com pg_restore) em ~/backups e apaga os que tiverem mais de 14 dias.
#
# Uso:  bash scripts/backup.sh
# Cron: 15 6 * * * bash /home/<usuario>/app-gastos/scripts/backup.sh >> /home/<usuario>/backups/backup.log 2>&1
set -euo pipefail

CONTAINER="${CONTAINER:-app-gastos-prod-postgres}"
DB_USER="${DB_USER:-appgastos}"
DB_NAME="${DB_NAME:-appgastos}"
PASTA="${PASTA_BACKUP:-$HOME/backups}"
DIAS="${DIAS_RETENCAO:-14}"

mkdir -p "$PASTA"
chmod 700 "$PASTA"

ARQUIVO="$PASTA/app-gastos_$(date +%Y-%m-%d_%H%M).dump"

# Grava primeiro num .tmp: se o pg_dump falhar no meio, não sobra um backup
# "pela metade" com cara de backup bom.
docker exec "$CONTAINER" pg_dump -U "$DB_USER" -d "$DB_NAME" -Fc > "$ARQUIVO.tmp"

if [ ! -s "$ARQUIVO.tmp" ]; then
  rm -f "$ARQUIVO.tmp"
  echo "$(date '+%F %T') ERRO: o backup saiu vazio" >&2
  exit 1
fi

mv "$ARQUIVO.tmp" "$ARQUIVO"
chmod 600 "$ARQUIVO"

# Retenção: apaga os backups mais antigos que $DIAS dias
find "$PASTA" -name 'app-gastos_*.dump' -mtime +"$DIAS" -delete

echo "$(date '+%F %T') backup ok: $ARQUIVO ($(du -h "$ARQUIVO" | cut -f1))"
