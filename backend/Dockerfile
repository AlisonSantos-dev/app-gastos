# =====================================================================
# Imagem do BACKEND (Spring Boot)
#
# Dois estágios ("multi-stage build"):
#   1. build:   uma imagem com o JDK e o Maven compila o projeto e gera o .jar
#   2. runtime: uma imagem só com o Java para RODAR (JRE), bem menor, que
#               recebe apenas o .jar. O código-fonte e o Maven ficam para trás.
#
# Os testes NÃO rodam aqui (-DskipTests): eles precisam do Docker
# (Testcontainers) e rodam antes, no seu PC e no GitHub Actions.
# =====================================================================

# ---------- 1. build ----------
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /build

# Primeiro só o pom.xml e o Maven Wrapper: assim as dependências ficam numa
# "camada" própria, e o Docker só baixa tudo de novo quando o pom.xml muda
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline

# Depois o código, e o empacotamento
COPY src/ src/
RUN ./mvnw -q -B -DskipTests package

# ---------- 2. runtime ----------
FROM eclipse-temurin:21-jre-alpine

# Não roda como root: um usuário sem privilégios, só para o app
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /build/target/*.jar app.jar
USER app

EXPOSE 8080

# O Docker pergunta ao actuator se o app está de pé (o wget já vem no Alpine)
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health > /dev/null || exit 1

# MaxRAMPercentage: o Java usa até 60% da memória do container para o heap
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "/app/app.jar"]
