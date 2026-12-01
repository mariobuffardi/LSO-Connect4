# Protocollo di comunicazione

- Trasporto: TCP, porta 5000.
- Formato: testo UTF-8, un messaggio per riga terminato da `\n`.
- Struttura: `COMANDO [argomenti separati da spazio]`.
- Lunghezza massima di una riga inviata dal client: 256 caratteri. Righe più lunghe vengono rifiutate con `ERR BAD_ARGS`. (Le righe del server, come `GAMES`, possono essere più lunghe.)
- Alla connessione il server invia `OK benvenuto`. Il client deve poi fare `LOGIN` prima di qualsiasi altro comando.
- I messaggi destinati a "tutti" o "gli altri" vengono inviati solo ai client che hanno già fatto `LOGIN`.

## Stati di una partita
`CREATA` → `IN_ATTESA` → `IN_CORSO` → `TERMINATA`

- `CREATA` dura solo il tempo della registrazione: il server la porta subito a `IN_ATTESA` e avvisa i client con `NEW_GAME`.
- Rivincita: `TERMINATA` → `IN_CORSO` con gli stessi due giocatori e la griglia azzerata.
- Parte opzionale (se implementata): `TERMINATA` → `IN_ATTESA`, con il vincitore come nuovo proprietario.

## ID della partita
Numero intero progressivo a partire da 1, assegnato dal server (contatore protetto da mutex). Un ID non viene mai riutilizzato.

## Nome del giocatore
Da 1 a 16 caratteri: solo lettere, cifre e `_` (niente spazi né `:`), univoco tra i giocatori collegati. Altrimenti `ERR BAD_ARGS` o `ERR NAME_TAKEN`.

## Client → Server
| Comando | Significato |
|---|---|
| `LOGIN <nome>` | registrazione con un nome univoco |
| `CREATE` | crea una nuova partita |
| `LIST` | elenco delle partite |
| `JOIN <id>` | richiesta di partecipare alla partita `<id>` |
| `CANCEL_JOIN <id>` | ritira la propria richiesta per la partita `<id>` |
| `CANCEL_GAME <id>` | il creatore cancella una sua partita `IN_ATTESA` |
| `ACCEPT <id> <nome>` / `REJECT <id> <nome>` | risposta del creatore alla richiesta di `<nome>` per la partita `<id>` (gli stessi valori di `JOIN_REQUEST`) |
| `MOVE <colonna>` | mossa, colonna da 0 a 6 |
| `REMATCH YES` / `REMATCH NO` | nuova partita a fine gioco |
| `LEAVE` | lascia la partita in cui si trova (abbandono) |
| `QUIT` | disconnessione |

## Server → Client
| Messaggio | Destinatari | Significato |
|---|---|---|
| `OK` / `ERR <codice> [testo]` | mittente | esito del comando |
| `GAMES <id:creatore:stato> ...` | mittente | risposta a `LIST` (solo `GAMES` se non ci sono partite) |
| `NEW_GAME <id> <creatore>` | tutti, creatore compreso | nuova partita disponibile (così il creatore conosce l'ID) |
| `JOIN_REQUEST <id> <nome>` | creatore | qualcuno chiede di entrare |
| `JOIN_SENT <id> <creatore>` | richiedente | dopo l'`OK` di `JOIN`: la richiesta è registrata |
| `JOIN_CANCELLED <id> <nome>` | creatore (e il richiedente, se ha usato `CANCEL_JOIN`) | una richiesta è stata ritirata (`CANCEL_JOIN`, richiedente disconnesso o entrato in un'altra partita) |
| `ACCEPTED <id>` / `REJECTED <id>` | richiedente | esito della richiesta |
| `START <id> <colore> <avversario>` | i due giocatori | inizio partita: il tuo colore (`R` o `G`) e il nome dell'avversario |
| `BOARD <42 caratteri>` | i due giocatori | griglia 6x7 riga per riga, dall'alto (`.` vuota, `R`/`G` pedine) |
| `TURN YOU` / `TURN OPP` | i due giocatori | di chi è il turno |
| `OPPONENT_LEFT` | l'avversario | l'altro giocatore ha lasciato la partita |
| `GAME_BUSY <id>` | gli altri | partita in corso, non più disponibile |
| `GAME_REMOVED <id>` | gli altri (con `CANCEL_GAME` anche il creatore) | partita tolta dall'elenco: cancellata mentre era in attesa, oppure chiusa dopo la fine (niente rivincita) |
| `WIN_LINE <r> <c> <r> <c> <r> <c> <r> <c>` | i due giocatori | le 4 pedine vincenti (riga e colonna, da 0), prima di `RESULT`, solo se qualcuno ha fatto quattro |
| `RESULT WIN` / `LOSE` / `DRAW` | i due giocatori | esito |
| `GAME_OVER <id>` | gli altri | partita conclusa |

## Risposte ai comandi
- I comandi riusciti rispondono `OK`, tranne `LIST` (risponde `GAMES`) e `MOVE` (vedi sotto).
- Un comando non valido riceve solo `ERR <codice>` e non cambia nulla nello stato del server.
- `QUIT`: il server risponde `OK`, chiude la connessione e applica le regole di disconnessione.

## Regole

### Svolgimento della partita
- Il creatore gioca con `R` e muove per primo; l'avversario gioca con `G`.
- All'inizio (`START`) i due giocatori ricevono `START`, `BOARD` e `TURN`; gli altri client ricevono `GAME_BUSY <id>`.
- Dopo una `MOVE` valida il server non invia `OK`: invia `BOARD` e `TURN` a entrambi i giocatori.
- Se la mossa chiude la partita (quattro in fila in orizzontale, verticale o diagonale, oppure griglia piena), il server invia `BOARD`, poi (se c'è un vincitore) `WIN_LINE` con le 4 pedine della fila, e infine `RESULT` ai due giocatori, e `GAME_OVER <id>` agli altri. La partita passa a `TERMINATA`.

### Richieste di JOIN
- Ogni partita `IN_ATTESA` ha una lista di richieste, di massimo 20.
- Il creatore può accettarne una sola con `ACCEPT <id> <nome>`. Quando accetta, la partita passa a `IN_CORSO` e tutte le altre richieste ricevono `REJECTED <id>`.
- `REJECT <id> <nome>` toglie quella richiesta dalla lista e invia `REJECTED <id>` al richiedente.
- Un giocatore può avere una sola richiesta in attesa alla volta.
- Non si può fare `JOIN` a una partita creata da sé.
- Dopo l'`OK` di `JOIN` il richiedente riceve `JOIN_SENT <id> <creatore>`. Con `CANCEL_JOIN <id>` può ritirare la richiesta (per esempio per chiederne un'altra): riceve `OK`, e sia lui sia il creatore ricevono `JOIN_CANCELLED <id> <nome>`. Se la richiesta non esiste più (già accettata o rifiutata): `ERR NO_SUCH_REQUEST`.
- Il creatore può cancellare una sua partita `IN_ATTESA` con `CANCEL_GAME <id>`: riceve `OK`, i richiedenti ricevono `REJECTED <id>` e tutti i client, creatore compreso, ricevono `GAME_REMOVED <id>`. Il posto si libera anche per il limite di 5 partite. Se la partita non è sua: `ERR NOT_CREATOR`; se non è più in attesa: `ERR GAME_NOT_AVAILABLE`.
- Se un richiedente si disconnette, o se nel frattempo entra in un'altra partita, la sua richiesta viene ritirata e il creatore riceve `JOIN_CANCELLED <id> <nome>`.

### Una sola partita attiva per giocatore
- Un giocatore può creare più partite, ma può giocarne una sola alla volta.
- Può avere al massimo 5 partite `IN_ATTESA` create da lui: un altro `CREATE` riceve `ERR TOO_MANY_GAMES`. Quando una sua partita inizia o viene rimossa, il posto si libera.
- Durante una partita `IN_CORSO` non può fare `CREATE` né `JOIN` (`ERR ALREADY_IN_GAME`).
- Quando entra in una partita `IN_CORSO` (come creatore o come avversario accettato), le sue altre partite `IN_ATTESA` vengono cancellate: gli altri client ricevono `GAME_REMOVED <id>` e i richiedenti ricevono `REJECTED <id>`. Anche la sua eventuale richiesta di JOIN in attesa viene ritirata.

### Disconnessione
- Se un giocatore si disconnette (anche chiudendo la GUI) durante una partita `IN_CORSO`, vince a tavolino l'avversario: riceve `OPPONENT_LEFT` e poi `RESULT WIN`. Gli altri client ricevono `GAME_OVER <id>`. La partita passa a `TERMINATA`, senza rivincita, e viene chiusa (`GAME_REMOVED <id>` agli altri).
- Se si disconnette il creatore di una partita `IN_ATTESA`, la partita viene rimossa: gli altri ricevono `GAME_REMOVED <id>` e i richiedenti `REJECTED <id>`.
- `LEAVE` (abbandono) si tratta come una disconnessione, ma il giocatore resta collegato: riceve `OK` e torna libero di creare o cercare partite. Durante una partita `IN_CORSO` l'avversario vince a tavolino; a partita `TERMINATA` vale come `REMATCH NO`.
- `QUIT` e una disconnessione improvvisa (il server la rileva quando `recv` restituisce 0 o un errore) si trattano allo stesso modo.

### Rivincita
- A fine partita il server attende `REMATCH` da entrambi i giocatori.
- Se tutti e due rispondono `YES`, la griglia viene azzerata e la partita torna `IN_CORSO`: i colori restano uguali e muove per primo chi non aveva iniziato la partita precedente. I giocatori ricevono `START`, `BOARD` e `TURN`; gli altri client ricevono `GAME_BUSY <id>`.
- Se uno risponde `NO` o si disconnette, l'altro riceve `OPPONENT_LEFT` e la partita viene chiusa: esce dall'elenco e gli altri client ricevono `GAME_REMOVED <id>`. Entrambi tornano liberi di creare o cercare partite.
- Finché non risponde a `REMATCH`, il giocatore resta legato alla partita: un suo `CREATE` o `JOIN` vale come `REMATCH NO` e poi viene eseguito normalmente.

## Codici di errore
Formato: `ERR <CODICE>`, con testo libero facoltativo dopo il codice. Il client reagisce al codice, non al testo.

| Codice | Quando |
|---|---|
| `ERR UNKNOWN_COMMAND` | comando non riconosciuto |
| `ERR BAD_ARGS` | argomenti mancanti o non validi, nome non valido, riga troppo lunga |
| `ERR NOT_LOGGED` | comando prima di `LOGIN` |
| `ERR ALREADY_LOGGED` | `LOGIN` già fatto |
| `ERR NAME_TAKEN` | nome già usato da un altro |
| `ERR ALREADY_IN_GAME` | `CREATE` o `JOIN` mentre hai una partita in corso |
| `ERR NO_SUCH_GAME` | l'ID non esiste |
| `ERR GAME_NOT_AVAILABLE` | la partita non è `IN_ATTESA` (`JOIN`, `ACCEPT`, `REJECT`, `CANCEL_GAME`) |
| `ERR OWN_GAME` | `JOIN` su una partita creata da te |
| `ERR ALREADY_REQUESTED` | hai già una richiesta `JOIN` in attesa |
| `ERR REQUESTS_FULL` | la lista di 20 richieste è piena |
| `ERR NOT_CREATOR` | `ACCEPT`, `REJECT` o `CANCEL_GAME` da chi non è il creatore |
| `ERR NO_SUCH_REQUEST` | nessuna richiesta da quel nome (`ACCEPT`/`REJECT`), oppure nessuna propria richiesta per quella partita (`CANCEL_JOIN`) |
| `ERR NOT_PLAYING` | `MOVE` senza una partita in corso, oppure `LEAVE` senza una partita |
| `ERR NOT_YOUR_TURN` | `MOVE` quando non tocca a te |
| `ERR BAD_COLUMN` | colonna fuori da 0-6 |
| `ERR COLUMN_FULL` | colonna già piena |
| `ERR NO_REMATCH_PENDING` | `REMATCH` quando la partita non è terminata |
| `ERR TOO_MANY_GAMES` | `CREATE` quando hai già 5 partite `IN_ATTESA` create da te |
| `ERR SERVER_FULL` | `CREATE` quando il server ha già il numero massimo di partite |
