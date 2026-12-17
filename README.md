# App de Gastos

[![CI](https://github.com/AlisonSantos-dev/app-gastos/actions/workflows/ci.yml/badge.svg)](https://github.com/AlisonSantos-dev/app-gastos/actions/workflows/ci.yml)

Aplicativo para controle de gastos familiares com **Open Finance**. Ele importa automaticamente as compras dos cartões e contas, ajuda a identificar e destinar cada compra para a pessoa certa, fecha o mês com o total de cada pessoa conferido contra as faturas e controla os recebimentos.

> ✅ **Em produção desde a v1.0.0.** Os próximos passos estão no roteiro abaixo e nas [releases](../../releases).

## O problema

Controlar os gastos de vários cartões (titular e adicionais) usados por pessoas diferentes da família exige preencher uma planilha à mão todo mês: conferir cada compra no app do banco, descobrir de quem foi, dividir o que é compartilhado e calcular quanto cada pessoa deve.

## A solução

- **Importação automática** das transações e faturas via Open Finance.
- **Identificação em cascata** de cada compra (CNPJ, estabelecimento, descrição, categoria), com uma legenda que aprende com as correções.
- **Destino por pessoa**, a partir do cartão usado, de regras e de ajustes manuais.
- **Divisões** de compras, eventos e contas fixas entre várias pessoas.
- **Fechamento mensal** com conferência automática contra o total oficial das faturas.
- **Controle de recebimentos**, com sugestão de Pix e confirmação manual.
- **Acesso por perfil:** o administrador vê tudo; cada membro vê só o que é dele.

## Como funciona

```mermaid
flowchart LR
    Bancos[Bancos] -->|Open Finance| Pluggy[Pluggy]
    Pluggy -->|API + webhook| Backend[Backend<br/>Spring Boot]
    Backend <--> DB[(PostgreSQL)]
    Frontend[Frontend<br/>Angular PWA] -->|HTTPS| Caddy[Caddy]
    Caddy --> Backend
```

1. Os bancos compartilham os dados (somente leitura) pelo Open Finance, através da Pluggy.
2. O backend sincroniza as contas, os cartões, as faturas e as transações, sem duplicar nada.
3. Cada lançamento é classificado (compra, estorno, pagamento de fatura, tarifa, transferência própria, recebimento), e o que não é gasto sai dos totais.
4. A **legenda em cascata** dá nome, categoria e dono às compras, por CNPJ, estabelecimento, descrição ou MCC.
5. O dono que a legenda não define vem do **cartão** usado (ou da conta).
6. O que ficou sem dono ou sem nome vai para a **caixa de entrada**, onde é resolvido com um clique, valendo para todas as parcelas.
7. Compras podem ser **divididas** entre várias pessoas (iguais, por valor ou por percentual), sem perder um centavo, inclusive por regras e em eventos.
8. As **contas fixas** (água, luz, financiamento) são geradas todo mês, com o rateio de cada uma, e o pagamento é encontrado sozinho no extrato.
9. O **fechamento do mês** junta cartões, conta corrente e contas fixas no total de cada pessoa, confere cada fatura contra o total oficial do banco e, quando publicado, vira uma foto congelada.
10. Os **recebimentos** mostram quem já pagou o mês, com os Pix recebidos sugeridos pelo nome no extrato.

O acesso é protegido por **login com token (JWT)**. O administrador vê e faz tudo; cada **membro** da família vê só o que é seu: os meses publicados, os pagamentos que fez, as contas fixas que pode ver, e pode contestar uma compra que não reconhece ("Não é minha").

Toda decisão automática guarda a sua origem (banco, regra, cartão), e uma **edição manual nunca é sobrescrita**.

Mais detalhes em [Arquitetura e decisões](docs/arquitetura.md).

## Stack

| Camada | Tecnologias |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring Data JPA, PostgreSQL 17, Flyway |
| Segurança | Spring Security, JWT (HS256), BCrypt |
| Testes | JUnit 5, AssertJ, Testcontainers |
| Planilhas | Apache POI |
| Frontend | Angular 22 (standalone, signals), SCSS, PWA (service worker) |
| Integração | Open Finance via Pluggy |
| Infra | Docker, Docker Compose, Caddy, GitHub Actions, VPS Linux |

## Como rodar localmente

### Pré-requisitos

- Java 21
- Docker e Docker Compose
- Uma aplicação na [Pluggy](https://dashboard.pluggy.ai) com os bancos conectados

### Passo a passo

1. Clone o repositório e entre na pasta:

   ```bash
   git clone https://github.com/AlisonSantos-dev/app-gastos.git
   cd app-gastos
   ```

2. Crie o arquivo de variáveis de ambiente a partir do modelo e preencha os valores (senha do banco, credenciais e ids dos bancos na Pluggy):

   ```bash
   cp .env.example .env
   ```

   > No Windows (PowerShell): `Copy-Item .env.example .env`

3. Suba o banco de dados:

   ```bash
   docker compose up -d
   ```

4. Rode a API:

   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```

   > No Windows (PowerShell): `.\mvnw spring-boot:run`

5. Confira se está tudo no ar em [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health).

6. Faça a primeira sincronização:

   ```bash
   curl -X POST http://localhost:8080/api/sync
   ```

> Se a porta `5432` já estiver em uso na sua máquina, troque o valor de `DB_PORT` no `.env`.

### Testes

Os testes de integração sobem um PostgreSQL descartável com o **Testcontainers**, então o **Docker precisa estar rodando**. Eles nunca tocam no banco de desenvolvimento.

```bash
cd backend
./mvnw test
```

### Segurança

O `.env` precisa de três variáveis a mais:

- `JWT_SECRET`: a chave que assina os tokens (pelo menos 32 caracteres). No PowerShell:
  `$bytes = New-Object byte[] 48; [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes); [Convert]::ToBase64String($bytes)`
- `ADMIN_EMAIL` e `ADMIN_SENHA`: o primeiro administrador, criado na primeira vez que o app sobe sem nenhum usuário.

Depois, faça login em `POST /api/auth/login` e envie o token em todas as requisições: `Authorization: Bearer <token>`.

### Frontend

Pré-requisitos: **Node.js 24** e o **Angular CLI** (`npm install -g @angular/cli`). O backend precisa estar rodando.

```bash
cd frontend
npm install      # só na primeira vez
ng serve         # http://localhost:4200
```

O front chama a API em `http://localhost:8080/api`, e o backend só aceita chamadas do navegador vindas das origens em `CORS_ORIGENS` (padrão: `http://localhost:4200`).

Para testar a versão instalável (PWA), que só existe no build de produção:

```bash
ng build
npx http-server dist/frontend/browser -p 4200 -P "http://localhost:4200?"
```

Telas: login, início (painel do mês e "Sincronizar agora"), dashboard (categorias, evolução de 12 meses, comprometido, pessoas, cartões e parcelas), caixa de entrada (com o editor na própria tela: nome, categoria, dono, divisão e regra), transações (edição, divisão e regras), fechamento (com cópia da conta para o WhatsApp), recebimentos, contestações e cadastros (pessoas, cartões e contas, regras, contas fixas, divisões e usuários). O **membro** vê o início com o último mês fechado, o próprio dashboard e a área "Meus meses", com o detalhe de cada mês e o botão "Não é meu".

### Rodar com Docker (como em produção)

O app inteiro em containers: o banco, o backend e o **Caddy**, que serve o Angular, repassa o `/api` para o backend e cuida do https (certificado automático do Let's Encrypt).

```bash
docker compose -f docker-compose.prod.yml up -d --build
```

- **No seu PC** (sem `DOMINIO` no `.env`): o app abre em `http://localhost`.
- **Na VPS** (com `DOMINIO=seu.dominio` no `.env`): o app abre em `https://seu.dominio`, e o Caddy tira e renova o certificado sozinho.

Ele usa o mesmo `.env` da raiz, e os containers e o banco ficam separados dos de desenvolvimento (`docker-compose.yml`).

Deploy na VPS, atualização, backup diário e restauração: [docs/deploy.md](docs/deploy.md).

## Endpoints

| Método | Caminho | O que faz |
|---|---|---|
| `POST` | `/api/sync` | Sincroniza contas, cartões, faturas e transações com a Pluggy |
| `POST` | `/api/classificacao/reclassificar` | Reaplica as regras de classificação (preserva as manuais) |
| `GET` | `/api/contas` | Contas com os seus cartões |
| `GET` | `/api/faturas?contaId=` | Faturas de um cartão, conciliadas com o total oficial |
| `GET` | `/api/transacoes` | Transações com filtros e paginação |
| `PATCH` | `/api/transacoes/{id}` | Edição manual (descrição, categoria, dono, classificação), propagada às parcelas |
| `GET` `POST` `PUT` `DELETE` | `/api/pessoas` | Cadastro de pessoas |
| `GET` `PUT` | `/api/cartoes` | Configuração dos cartões (dono fixo ou compartilhado) |
| `PUT` | `/api/contas/{id}` | Nome e dono padrão das contas |
| `GET` `POST` `PUT` `DELETE` | `/api/regras` | Regras da legenda |
| `POST` | `/api/legenda/reaplicar` | Reaplica a legenda e mostra a cobertura |
| `GET` | `/api/legenda/pendentes` | Descrições sem regra mais frequentes |
| `GET` `POST` | `/api/caixa` | Caixa de entrada: listar, escolher o dono, confirmar |
| `POST` | `/api/importacao/planilha` | Importa a planilha antiga e sugere regras |
| `GET` `POST` | `/api/importacao/sugestoes` | Aprovar ou descartar as sugestões |
| `PUT` `DELETE` | `/api/transacoes/{id}/divisao` | Divide uma compra entre pessoas (ou desfaz) |
| `GET` `POST` `PUT` `DELETE` | `/api/divisoes-salvas` | Modelos de divisão (ex.: "Spotify Família") |
| `POST` | `/api/divisoes/lote` | Divide várias compras de uma vez (eventos) |
| `GET` `POST` `PUT` `DELETE` | `/api/contas-fixas` | Cadastro das contas fixas |
| `GET` `POST` | `/api/contas-fixas/competencias/{mês}` | As contas do mês: gerar e procurar os pagamentos no extrato |
| `GET` | `/api/fechamentos/{mês}` | O fechamento do mês (prévia ou publicado), com a conferência das faturas |
| `POST` `DELETE` | `/api/fechamentos/{mês}/publicar` | Publica (congela) ou reabre o mês |
| `GET` `POST` `DELETE` | `/api/recebimentos` | Quem já pagou o mês e as sugestões de Pix recebidos |
| `POST` | `/api/auth/login` | Login: e-mail e senha → token (aberto) |
| `GET` `POST` | `/api/auth/eu`, `/api/auth/senha` | O próprio usuário e a troca de senha |
| `GET` `POST` `DELETE` | `/api/usuarios` | Cadastro de usuários (admin) |
| `GET` `PUT` | `/api/contas-fixas/grupos` | Quem pode ver cada grupo de contas fixas (admin) |
| `GET` `POST` | `/api/contestacoes` | As contestações dos membros, e a resposta (admin) |
| `GET` | `/api/eu/meses` | **Membro:** os meses publicados, com o saldo de cada um |
| `GET` | `/api/eu/contas-fixas/{mês}` | **Membro:** as contas fixas que ele pode ver |
| `GET` `POST` | `/api/eu/contestacoes` | **Membro:** "Não é minha" |

| `GET` | `/api/pluggy/status` | Status da conexão com a Pluggy |

Todas as rotas, menos o login e o `/actuator/health`, exigem o token. As rotas `/api/eu` são de qualquer usuário logado (cada um vê só o que é seu); as outras, só do administrador.

Filtros de `/api/transacoes`: `contaId`, `cartao`, `faturaId`, `tipo`, `somenteGastos`, `de`, `ate`, `texto`, `pessoaId`, `tipoConta`, `competencia`, `categoria`, `semCategoria`, `pagina` e `tamanho`.

Uma transação só: `GET /api/transacoes/{id}` (o editor que abre na caixa de entrada).

Dashboard: `GET /api/dashboard/{competencia}?pessoaId=` (admin, ao vivo) e `GET /api/eu/dashboard/{competencia}` (membro, só os meses publicados).

## Estrutura do repositório

```
app-gastos/
├── backend/             # API em Spring Boot
├── frontend/            # App em Angular (PWA)
├── docs/                # Arquitetura, decisões e especificações
├── .claude/             # Configuração do Claude Code para o projeto
├── CLAUDE.md            # O guia que o Claude Code lê antes de trabalhar
├── docker-compose.yml   # Banco de dados para desenvolvimento
├── docker-compose.prod.yml  # Produção: banco + backend + Caddy (https)
└── .env.example         # Modelo das variáveis de ambiente
```

## Roteiro

- [x] **Fase 0:** Fundação (repositório, projeto e ambiente local)
- [x] **Fase 1:** Modelo de dados e integração com o Open Finance · `v0.1.0`
- [x] **Fase 2:** Identificação das compras · `v0.2.0`
- [x] **Fase 3:** Divisões, contas fixas e fechamento do mês · `v0.3.0`
- [x] **Fase 4:** Usuários, perfis e segurança · `v0.4.0`
- [x] **Fase 5:** Frontend em Angular · `v0.5.0`
- [x] **Fase 6:** Automação e deploy · `v1.0.0`
- [x] **Fase 7:** Dashboard · `v1.1.0`
- [ ] **Fase 8:** IA no desenvolvimento (Claude Code, `CLAUDE.md`, skills, subagentes, MCP e revisão de PR) · `v1.2.0`

## Privacidade

Este repositório não contém dados reais. Todos os exemplos usam dados fictícios, e as credenciais ficam fora do controle de versão. Dados de terceiros presentes nos pagamentos (documento e conta bancária) não são armazenados.
