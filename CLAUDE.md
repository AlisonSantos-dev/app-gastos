# App Gastos: guia para o Claude Code

App de gastos da família do Alison: importa as compras do cartão pelo Open Finance (Pluggy), ajuda a definir o dono de cada compra, fecha o mês por pessoa e mostra um dashboard. Substituiu a planilha `GASTOS_MENSAIS`. Em produção numa VPS (Hostinger), com PWA no celular.

O repositório é **público** e é portfólio: código, comentários, commits e PRs são lidos por outras pessoas.

## Como falar comigo

- Responda em **português do Brasil**, com tom direto e didático. Explique o porquê, comparando com o Spring quando ajudar (ex.: "o effect() é como um @EventListener").
- Antes de uma mudança grande, mostre o plano e espere o meu ok.
- No fim, diga o que mudou, como testar e o que ficou pendente. Não repita o diff.

## Stack

- **Backend** (`backend/`): Spring Boot 4.1, Java 21, Maven Wrapper, PostgreSQL 17, Flyway, Spring Security (JWT), Testcontainers.
- **Frontend** (`frontend/`): Angular 22 (standalone, signals, rotas com `loadComponent`), PWA, sem biblioteca de componentes ou de gráficos.
- **Produção**: `docker-compose.prod.yml` (postgres + backend + Caddy com https), deploy pelo GitHub Actions.

## Comandos (Windows, PowerShell, a partir da raiz)

- Testes do backend (o **Docker Desktop precisa estar aberto**, por causa do Testcontainers): `cd backend; .\mvnw test`
- Backend local: rodar `AppGastosApiApplication` no IntelliJ (lê o `.env` da raiz). Banco de dev: `docker compose up -d` (container `app-gastos-postgres`).
- Front local: `cd frontend; npx ng serve` → http://localhost:4200 (a API fica em http://localhost:8080/api)
- Build de produção do front: `cd frontend; npx ng build`
- Consultar o banco de dev (uma linha, sem colar SQL solto no PowerShell): `docker exec app-gastos-postgres psql -U appgastos -d appgastos -c "SELECT ..."`

## Fluxo de trabalho (sempre)

1. Cada mudança é uma **etapa** numa branch: `feat/NN-descricao` (ou `fix/`, `chore/`, `docs/`), criada a partir da `main` atualizada.
2. Rode `.\mvnw test` (e `npx ng build`, se mexeu no front) **antes** de dizer que terminou. Informe o total de testes.
3. Commits em português, com prefixo: `feat:`, `fix:`, `chore:`, `docs:`.
4. PR com título e descrição em português (o que muda + testes). O **CI** (`.github/workflows/ci.yml`) precisa ficar verde.
5. **Nunca** faça merge, push na `main`, deploy (workflow "Deploy") ou release sem eu pedir.

## Segurança e privacidade (regras duras)

- **Nunca** leia, mostre, copie nem commite o `.env` (tem as chaves da Pluggy, o JWT_SECRET, a senha do banco e do Gmail). Para saber os nomes das variáveis, use o `.env.example`.
- Nada de dados pessoais no código, nos testes ou nos commits: CPF, dados bancários de terceiros, a planilha, arquivos `.dump`, a chave PIX, o nome ou o IP da VPS (em produção, o domínio vem da variável `DOMINIO`).
- Nos testes, use nomes e e-mails inventados (ex.: `dono.painel@teste.com`).
- Segredo nunca vai em código: sempre variável de ambiente, lida pelo `application.yaml`.

## Regras do domínio (não quebre)

- O app é sobre **compras no cartão de crédito**. A **conta corrente fica fora** do fechamento e da caixa (é só um extrato à parte).
- O mês de uma compra é o **mês da fatura** (vencimento), não o da compra: uma compra de dezembro entra no fechamento de janeiro.
- Compra dividida vira **uma parte por pessoa** (tabela `rateio`). Fechamento e dashboard usam as mesmas partes e precisam bater.
- **Membro** (Gabi, mãe, pai) só vê os meses **publicados** e só a parte dele. A pessoa vem **sempre do token** (`UsuarioAtual`), nunca de um parâmetro. Rotas do membro: `/api/eu/**`. O resto de `/api/**` é só ADMIN.
- Edições manuais (nome, categoria, dono) **nunca** são sobrescritas pelas regras nem pelo sync.
- **Escopo por pessoa**: perfil sem `DADOS_FAMILIA_VER` vê e altera só as compras de cartão da própria pessoa (dona, parte da divisão, ou compra sem dono num cartão ligado a ela), nunca a conta corrente. Quem filtra são os services, via `EscopoPessoa` (o `@PreAuthorize` só diz "pode abrir a tela?"). Compra alheia responde 404; mês publicado não se altera; compra que sai do escopo volta para a Caixa com "revisar de novo".

## Convenções de código

- Nomes de classes, métodos e variáveis **em português** (`CalculadoraFechamento`, `competencia`, `pessoaId`), como o resto do projeto.
- Comentários didáticos em português, explicando o porquê (o Alison está aprendendo e o repositório é portfólio).
- Backend: lógica de conta em classes sem acesso a banco (ex.: `CalculadoraFechamento`, `CalculadoraDashboard`), fáceis de testar; o service busca os dados e chama a calculadora.
- **Migrations**: nunca altere uma `V*.sql` que já existe. Mudança no banco = arquivo novo `V{próximo número}__descricao.sql`.
- Testes de integração estendem `TesteDeIntegracao` (Postgres descartável, segredos de teste). O banco é **compartilhado entre as classes**: use dados isolados (ex.: um mês/ano que nenhum outro teste usa).
- Front: componentes standalone, `signal`/`computed`/`effect`, `input()`/`output()`, telas novas com `loadComponent` em `app.routes.ts`. A URL da API vem de `core/api.ts` (relativa `/api` em produção).
- Valores em dinheiro: `BigDecimal` no backend; no front, o pipe `currency: 'BRL'`.

## Onde está cada coisa

- `backend/src/main/java/dev/alisonsantos/appgastos/`: um pacote por assunto (`transacao`, `fatura`, `caixa`, `fechamento`, `dashboard`, `legenda` (regras), `divisao`, `sync` (Pluggy), `seguranca`, `membro`...).
- `backend/src/main/resources/db/migration/`: as migrations do Flyway.
- `frontend/src/app/pages/`: uma pasta por tela; `servicos/`: as chamadas à API; `shared/modelos.ts`: os tipos que espelham os DTOs do backend.
- `docs/deploy.md`: produção, backup e restauração. `scripts/`: backup e deploy.
