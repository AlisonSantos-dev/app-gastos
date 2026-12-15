#!/usr/bin/env bash
# Publica na VPS a versão que está na pasta (roda DEPOIS do git pull).
#
# Chamado pelo GitHub Actions (workflow Deploy), através do forced command
# da chave de deploy. Também dá para rodar na mão, na VPS:
#   cd ~/app-gastos && git pull --ff-only && bash scripts/deploy.sh
set -euo pipefail

cd "$(dirname "$0")/.."
COMPOSE=(docker compose -f docker-compose.prod.yml)
CONTAINER_BACKEND="app-gastos-prod-backend"

echo "==> Versão: $(git log -1 --format='%h %s')"

echo "==> Backup antes de publicar"
bash scripts/backup.sh

echo "==> Construindo e subindo"
"${COMPOSE[@]}" up -d --build

echo "==> Esperando o backend ficar saudável (até 3 minutos)"
estado="?"
for _ in $(seq 1 36); do
  estado=$(docker inspect --format '{{.State.Health.Status}}' "$CONTAINER_BACKEND" 2>/dev/null || echo "?")
  if [ "$estado" = "healthy" ]; then
    break
  fi
  sleep 5
done

if [ "$estado" != "healthy" ]; then
  echo "ERRO: o backend não ficou saudável (estado: $estado). Últimas linhas do log:" >&2
  "${COMPOSE[@]}" logs --tail 80 backend >&2
  exit 1
fi
echo "backend: healthy"

echo "==> Limpando imagens antigas (o disco da VPS agradece)"
docker image prune -f > /dev/null
docker builder prune -f --filter until=168h > /dev/null

"${COMPOSE[@]}" ps
echo "==> Publicado"
