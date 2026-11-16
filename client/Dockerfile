# ---------- Fase 1: compilazione con Maven ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Prima solo il pom.xml: scarica le dipendenze
COPY pom.xml .
RUN mvn -q dependency:go-offline

# Poi il codice sorgente: compila
COPY src ./src
RUN mvn -q compile

# ---------- Fase 2: esecuzione ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Prende dalla fase 1 solo le classi compilate
COPY --from=build /app/target/classes ./classes

# All'avvio parte il client in modalità console
CMD ["java", "-cp", "classes", "forza4.console.MainConsole"]