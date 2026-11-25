# ---------- Fase 1: compilazione (solo rete + console, niente JavaFX) ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY src ./src
# Si compilano solo i package che non usano JavaFX: rete e console
# (gui, controller e model usano JavaFX, che nel container non serve)
RUN find src/main/java/forza4/rete src/main/java/forza4/console -name '*.java' > sorgenti.txt \
 && javac -encoding UTF-8 -d classes @sorgenti.txt

# ---------- Fase 2: esecuzione ----------
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/classes ./classes
CMD ["java", "-cp", "classes", "forza4.console.MainConsole"]