# LSO-Connect4 — Forza 4 multi-client

Server in C e client in Java (grafico con JavaFX, oppure testuale) per giocare a Forza 4 in rete.
Il protocollo di comunicazione è descritto in [`docs/PROTOCOLLO.md`](docs/PROTOCOLLO.md).

## Requisiti

- Docker Desktop (deve essere aperto)
- JDK 21 o successivo
- Maven 3.9 o successivo

## 1. Scaricare il progetto

```bash
git clone https://github.com/mariobuffardi/LSO-Connect4.git
cd LSO-Connect4
```

## 2. Avviare il server

```bash
docker compose up -d --build server
```

Il server resta in ascolto sulla porta 5000.

## 3. Avviare il client grafico

In un nuovo terminale, dalla cartella del progetto:

```bash
cd client
mvn javafx:run
```

Per ogni giocatore apri un nuovo terminale e ripeti il comando.

## 4. Avviare il client testuale (facoltativo)

In un nuovo terminale, dalla cartella del progetto:

```bash
docker compose run --rm client
```

Scrivi `aiuto` per vedere i comandi.

## 5. Fermare tutto

```bash
docker compose down
```
