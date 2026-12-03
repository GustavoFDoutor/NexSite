# ---------------------------------------------------------------
# Receita para rodar a API do NexSite num serviço de hospedagem (ex.: Render).
# Nenhuma senha fica aqui: banco, admin e CORS vêm das variáveis de ambiente do serviço
# (veja "Publicar (deploy)" no README).
# ---------------------------------------------------------------

# 1) Compila: gera o .jar com o Maven e o Java 21
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
# baixa as dependências antes de copiar o código: se só o código mudar, essa etapa fica guardada e a montagem é mais rápida
RUN mvn -q -B dependency:go-offline
COPY src ./src
# os testes não rodam aqui: eles precisam do banco de teste (nexsite_test), que só existe no PC de desenvolvimento
RUN mvn -q -B -DskipTests package

# 2) Roda: só o Java (sem o Maven nem o código-fonte), com um usuário sem poderes de administrador
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 nexsite
COPY --from=build /app/target/*.jar app.jar
USER nexsite

# Memória: o plano grátis tem 512 MB, e o Java usa no máximo 75% disso (o resto fica para o sistema)
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -Xss512k"
# A porta vem da variável PORT do serviço (padrão 8080)
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
