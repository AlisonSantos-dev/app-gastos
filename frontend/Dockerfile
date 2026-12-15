# =====================================================================
# Imagem do FRONTEND + CADDY
#
# 1. build:   o Node compila o Angular para produção (ng build)
# 2. runtime: o Caddy, que faz três coisas ao mesmo tempo:
#      - serve os arquivos do Angular (o app);
#      - repassa o /api para o backend (mesmo endereço = sem CORS);
#      - pega e renova sozinho o certificado https (Let's Encrypt).
# =====================================================================

# ---------- 1. build ----------
FROM node:24-alpine AS build
WORKDIR /app

# Primeiro só as dependências (camada própria, como no backend)
COPY package.json package-lock.json ./
RUN npm ci

COPY . .
RUN npx ng build

# ---------- 2. runtime ----------
FROM caddy:2-alpine
COPY Caddyfile /etc/caddy/Caddyfile
COPY --from=build /app/dist/frontend/browser /srv
