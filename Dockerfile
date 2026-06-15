# ============================================================
# STAGE 1: BUILD
# ============================================================
FROM eclipse-temurin:21-jdk AS builder

# Install Maven explicitly — the JDK image doesn't include it
RUN apt-get update && \
    apt-get install -y maven && \
    apt-get clean && \
    rm -rf /var/lib/apt/lists/*

WORKDIR /build

COPY pom.xml .
RUN mvn -B -e dependency:go-offline

COPY src ./src
RUN mvn -B -e package

# ============================================================
# STAGE 2: RUN
# ============================================================
FROM eclipse-temurin:21-jre AS runner

RUN groupadd --system eldib && \
    useradd --system --gid eldib eldib

WORKDIR /app

COPY --from=builder /build/target/eldib-*.jar app.jar

RUN chown -R eldib:eldib /app

USER eldib

EXPOSE 8080

ENTRYPOINT ["java", \
            "-XX:+UseContainerSupport", \
            "-XX:MaxRAMPercentage=75.0", \
            "-jar", "app.jar"]