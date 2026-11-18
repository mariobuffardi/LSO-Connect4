# ---------- Fase 1: compilazione (solo rete + console, niente JavaFX) ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY src ./src
RUN find src/main/java -name '*.java' -not -path '*/gui/*' > sorgenti.txt \
 && javac -encoding UTF-8 -d classes @sorgenti.txt

# ---------- Fase 2: esecuzione ----------
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/classes ./classes
CMD ["java", "-cp", "classes", "forza4.console.MainConsole"]