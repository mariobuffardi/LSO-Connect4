# Protocollo di comunicazione (BOZZA)

- Trasporto: TCP, porta 5000.
- Formato: testo UTF-8, un messaggio per riga terminato da `\n`.
- Struttura: `COMANDO [argomenti separati da spazio]`.

## Stati di una partita
`CREATA` → `IN_ATTESA` → `IN_CORSO` → `TERMINATA` (→ `IN_ATTESA` in caso di nuova partita)

## Client → Server
| Comando | Significato |
|---|---|
| `LOGIN <nome>` | registrazione con un nome univoco |
| `CREATE` | crea una nuova partita |
| `LIST` | elenco delle partite |
| `JOIN <id>` | richiesta di partecipare alla partita `<id>` |
| `ACCEPT <nome>` / `REJECT <nome>` | risposta del creatore a una richiesta |
| `MOVE <colonna>` | mossa, colonna da 0 a 6 |
| `REMATCH YES` / `REMATCH NO` | nuova partita a fine gioco |
| `QUIT` | disconnessione |

## Server → Client
| Messaggio | Destinatari | Significato |
|---|---|---|
| `OK` / `ERR <motivo>` | mittente | esito del comando |
| `GAMES <id:stato> ...` | mittente | risposta a LIST |
| `NEW_GAME <id> <creatore>` | tutti | nuova partita disponibile |
| `JOIN_REQUEST <id> <nome>` | creatore | qualcuno chiede di entrare |
| `ACCEPTED <id>` / `REJECTED <id>` | richiedente | esito della richiesta |
| `START <id> <colore>` | i due giocatori | inizio partita |
| `BOARD <42 caratteri>` | i due giocatori | griglia 6x7 riga per riga (`.` vuota, `R`/`G` pedine) |
| `TURN YOU` / `TURN OPP` | i due giocatori | di chi è il turno |
| `GAME_BUSY <id>` | gli altri | partita in corso, non più disponibile |
| `RESULT WIN` / `LOSE` / `DRAW` | i due giocatori | esito |
| `GAME_OVER <id>` | gli altri | partita conclusa |

## Da definire
- Formato dell'ID partita
- Messaggi di errore (mossa non valida, non è il tuo turno, colonna piena, ...)
- Comportamento in caso di disconnessione durante una partita