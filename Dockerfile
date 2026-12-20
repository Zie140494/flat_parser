FROM maven:3.9.9-eclipse-temurin-17 AS builder
WORKDIR /build

COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn package -DskipTests -B

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

RUN apt-get update && \
    apt-get install -y --no-install-recommends unzip ca-certificates && \
    rm -rf /var/lib/apt/lists/*

COPY --from=builder /build/target/flat-parser-*.jar /app/app.jar

# Устанавливаем Chromium и системные зависимости для Playwright
RUN unzip -q /app/app.jar "BOOT-INF/lib/*" -d /tmp/pw && \
    java -cp "/tmp/pw/BOOT-INF/lib/*" com.microsoft.playwright.CLI install --with-deps chromium && \
    rm -rf /tmp/pw

ENV JAVA_OPTS="-Xms256m -Xmx768m"
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
