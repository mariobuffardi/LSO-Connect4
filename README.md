# LSO-Connect4 — Forza 4 multi-client

Progetto per il corso di **Laboratorio di Sistemi Operativi**.

Il server è scritto in **C** (socket TCP, un thread per client) e gestisce più partite di Forza 4 contemporaneamente. Il client è scritto in **Java 21**, in due versioni: una **grafica** (JavaFX) e una **testuale** (console). Server e client comunicano con un protocollo testuale a righe, descritto in [`docs/PROTOCOLLO.md`](docs/PROTOCOLLO.md).

## Struttura del repository

```
server/              server in C
  src/               main, rete, stato, comandi, partita, gioco
  test/              prove automatiche delle regole di gioco
  Makefile
  Dockerfile
client/              client in Java (progetto Maven)
  src/main/java/forza4/
    rete/            connessione e protocollo (usati da GUI e console)
    model/           dati della lobby e della partita
    controller/      logica delle schermate
    gui/             interfaccia grafica JavaFX
    console/         client testuale
  Dockerfile         immagine del client testuale
docs/PROTOCOLLO.md   comandi e messaggi tra client e server
docker-compose.yml
```

## Requisiti

| Per | Serve |
|---|---|
| server e client testuale con Docker | Docker Desktop (con Docker Compose) |
| client grafico | JDK 21 e Maven 3.9 o successivi |
| server senza Docker (facoltativo) | `gcc` o `clang` e `make`, su Linux, macOS o WSL |

Su Windows il server senza Docker va compilato dentro **WSL**, perché usa le socket e i thread POSIX.

## Avvio rapido

Tutti i comandi si eseguono dalla cartella principale del repository.

```bash
git clone https://github.com/mariobuffardi/LSO-Connect4.git
cd LSO-Connect4
```

### 1. Server (con Docker)

```bash
docker compose up -d --build server
```

Il server resta in ascolto sulla porta **5000**. Per vedere i suoi messaggi usa `docker compose logs -f server`. Per fermarlo usa `docker compose down`.

> Dopo ogni modifica al codice del server bisogna ricostruire il container,
> altrimenti continua a girare la versione vecchia:
> ```bash
> docker compose down
> docker compose up -d --build server
> ```

### 2. Client grafico (JavaFX)

In un altro terminale:

```bash
cd client
mvn javafx:run
```

Al primo avvio Maven scarica JavaFX, quindi serve la connessione a Internet. Per simulare più giocatori sullo stesso computer, apri più terminali e ripeti il comando in ognuno.

### 3. Client testuale (Docker)

```bash
docker compose run --rm client
```

Ogni comando apre un nuovo giocatore. Il client si collega da solo al container del server.

## Avvio senza Docker (facoltativo)

**Server**

```bash
cd server
make
./server
```

Per eseguire le prove delle regole di gioco usa `make test`. Per cancellare i file compilati usa `make clean`.

**Client testuale**, senza Docker e senza JavaFX:

```bash
cd client
mvn compile
java -cp target/classes forza4.console.MainConsole
```

## Collegarsi a un server su un altro computer

I due client leggono indirizzo e porta da due variabili d'ambiente. Se non sono impostate, usano `localhost:5000`.

```bash
SERVER_HOST=192.168.1.20 SERVER_PORT=5000 mvn javafx:run
```

## Come si gioca

1. Inserisci un nome: da 1 a 16 caratteri, solo lettere, cifre e `_`.
2. Nella lobby puoi **creare** una partita o chiedere di **unirti** a quella di un altro giocatore.
3. Chi ha creato la partita **accetta** o **rifiuta** le richieste. Quando ne accetta una, la partita inizia.
4. Il creatore gioca con il **rosso** e fa la prima mossa. Vince chi allinea 4 pedine in orizzontale, in verticale o in diagonale.
5. A fine partita tutti e due possono chiedere la **rivincita**. Nella rivincita la prima mossa passa all'altro giocatore.

Regole della lobby:
- ogni giocatore può avere al massimo **5 partite in attesa** e può giocarne una sola alla volta;
- può avere una sola richiesta in attesa, che può ritirare;
- può eliminare una sua partita finché nessuno l'ha ancora iniziata;
- se un giocatore abbandona o si disconnette durante la partita, l'avversario **vince a tavolino**.

### Comandi del client testuale

| Comando | Effetto |
|---|---|
| `lista` | elenco delle partite |
| `crea` | crea una nuova partita |
| `entra <id>` | chiedi di entrare nella partita `<id>` |
| `ritira` | ritira la tua richiesta |
| `elimina <id>` | elimina una tua partita in attesa |
| `accetta <nome>` / `rifiuta <nome>` | rispondi a chi vuole entrare nella tua partita |
| `1` … `7` | durante la partita: inserisci la pedina in quella colonna |
| `si` / `no` | a fine partita: rivincita o no |
| `abbandona` | lascia la partita |
| `aiuto` | mostra i comandi |
| `esci` | chiudi il programma |

Una riga che inizia con `/` viene inviata al server così com'è (per esempio `/LIST`). Serve per provare il protocollo a mano.

## Problemi frequenti

| Problema | Soluzione |
|---|---|
| `bind: Address already in use` | La porta 5000 è già usata, di solito da un server lasciato acceso. Esegui `docker compose down` oppure chiudi l'altro `./server`. |
| Il client dice che non riesce a collegarsi | Controlla che il server sia acceso con `docker compose ps`. |
| Una modifica al server non ha effetto | Ricostruisci il container (vedi il riquadro al punto 1). |
| `mvn: command not found` | Installa Maven e un JDK 21, e controlla `java -version` e `mvn -version`. |

## Autori

- Mario Buffardi
- Salvatore Di Fiore
