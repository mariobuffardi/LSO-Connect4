/*
 * comandi.c - Riconoscimento ed esecuzione dei comandi ricevuti dai client.
 * Formato di una riga (vedi PROTOCOLLO.md): COMANDO [argomenti separati da spazio]
 *
 * Ogni comando viene eseguito con mutex_stato preso, dall'inizio alla fine:
 * controlli, modifiche allo stato e messaggi inviati avvengono "tutti insieme",
 * senza che un altro thread possa cambiare i dati nel mezzo.
 */
#include <ctype.h>    // isalnum, isdigit
#include <stdio.h>    // snprintf
#include <string.h>   // strchr, strcmp, strlen, strcpy

#include "comandi.h"
#include "stato.h"    // giocatori[], partite[], funzioni di invio
#include "partita.h"  // inizio, fine, rivincita, abbandono

/* Un nome valido ha da 1 a 16 caratteri: solo lettere, cifre e '_' (vedi PROTOCOLLO.md) */
static bool nome_valido(const char *nome) {
    size_t lung = strlen(nome);
    if (lung < 1 || lung > LUNG_NOME) return false;
    for (size_t k = 0; k < lung; k++) {
        unsigned char c = (unsigned char)nome[k];
        if (!isalnum(c) && c != '_') return false;
    }
    return true;
}

/* LOGIN <nome>: assegna il nome al giocatore. */
static void cmd_login(int i, const char *argomenti) {
    if (loggato(i)) {
        invia_a_giocatore(i, "ERR ALREADY_LOGGED\n");
        return;
    }
    if (!nome_valido(argomenti)) {
        invia_a_giocatore(i, "ERR BAD_ARGS nome non valido\n");
        return;
    }
    for (int k = 0; k < MAX_GIOCATORI; k++) {
        if (giocatori[k].occupato && strcmp(giocatori[k].nome, argomenti) == 0) {
            invia_a_giocatore(i, "ERR NAME_TAKEN\n");
            return;
        }
    }
    strcpy(giocatori[i].nome, argomenti);   // sicuro: la lunghezza è già stata controllata
    invia_a_giocatore(i, "OK\n");
}

/* Se il giocatore aspetta ancora la rivincita (partita TERMINATA) e fa
   CREATE, JOIN o ACCEPT, vale come REMATCH NO (vedi PROTOCOLLO.md). */
static void lascia_partita_finita(int i) {
    if (giocatori[i].partita_id == 0) return;
    Partita *p = trova_partita(giocatori[i].partita_id);
    if (p != NULL && p->stato == TERMINATA) {
        partita_abbandona(i);
    }
}

/* CREATE: nuova partita IN_ATTESA, annunciata a tutti con NEW_GAME. */
static void cmd_create(int i) {
    lascia_partita_finita(i);
    if (giocatori[i].partita_id != 0) {
        invia_a_giocatore(i, "ERR ALREADY_IN_GAME\n");
        return;
    }

    /* Al massimo MAX_CREATE partite in attesa create dallo stesso giocatore,
       così uno solo non può occupare tutti i posti del server */
    int create = 0;
    for (int k = 0; k < MAX_PARTITE; k++) {
        if (partite[k].occupata && partite[k].creatore == i && partite[k].stato == IN_ATTESA)
            create++;
    }
    if (create >= MAX_CREATE) {
        invia_a_giocatore(i, "ERR TOO_MANY_GAMES\n");
        return;
    }

    /* Ricerca di un posto libero nell'array delle partite */
    Partita *p = NULL;
    for (int k = 0; k < MAX_PARTITE; k++) {
        if (!partite[k].occupata) { p = &partite[k]; break; }
    }
    if (p == NULL) {
        invia_a_giocatore(i, "ERR SERVER_FULL troppe partite\n");
        return;
    }

    p->occupata    = true;
    p->id          = prossimo_id_partita++;
    /* CREATA dura solo il tempo della registrazione: passa subito a IN_ATTESA */
    p->stato       = IN_ATTESA;
    p->creatore    = i;
    p->avversario  = NESSUNO;
    p->turno       = NESSUNO;
    p->primo       = NESSUNO;
    p->rivincita_creatore   = false;
    p->rivincita_avversario = false;
    p->n_richieste = 0;
    gioco_svuota(p->griglia);

    invia_a_giocatore(i, "OK\n");

    char msg[64];
    snprintf(msg, sizeof(msg), "NEW_GAME %d %s\n", p->id, giocatori[i].nome);
    invia_a_tutti(msg, NESSUNO, NESSUNO);   // a tutti, creatore compreso
}

/* LIST: GAMES id:creatore:stato ... (solo "GAMES" se non ci sono partite) */
static void cmd_list(int i) {
    /* 64 partite x circa 40 caratteri ciascuna stanno comodamente in 4096 byte */
    char msg[4096];
    size_t usati = (size_t)snprintf(msg, sizeof(msg), "GAMES");

    for (int k = 0; k < MAX_PARTITE; k++) {
        Partita *p = &partite[k];
        if (!p->occupata) continue;
        usati += (size_t)snprintf(msg + usati, sizeof(msg) - usati, " %d:%s:%s",
                                  p->id, giocatori[p->creatore].nome, nome_stato(p->stato));
    }
    snprintf(msg + usati, sizeof(msg) - usati, "\n");
    invia_a_giocatore(i, msg);
}

/* Legge un numero intero non negativo scritto solo con cifre: l'ID di una partita
   oppure la colonna di MOVE. Restituisce il numero, oppure -1 se il testo non è valido. */
static int leggi_id(const char *testo) {
    size_t lung = strlen(testo);
    if (lung < 1 || lung > 9) return -1;   // al massimo 9 cifre: niente overflow di int
    int valore = 0;
    for (size_t k = 0; k < lung; k++) {
        if (!isdigit((unsigned char)testo[k])) return -1;
        valore = valore * 10 + (testo[k] - '0');
    }
    return valore;
}

/* JOIN <id>: chiede di entrare nella partita <id>.
   La richiesta finisce nella lista della partita e il creatore riceve JOIN_REQUEST. */
static void cmd_join(int i, const char *argomenti) {
    int id = leggi_id(argomenti);
    if (id <= 0) {
        invia_a_giocatore(i, "ERR BAD_ARGS JOIN vuole l'ID della partita\n");
        return;
    }
    lascia_partita_finita(i);
    if (giocatori[i].partita_id != 0) {
        invia_a_giocatore(i, "ERR ALREADY_IN_GAME\n");
        return;
    }
    if (giocatori[i].richiesta_id != 0) {
        invia_a_giocatore(i, "ERR ALREADY_REQUESTED\n");
        return;
    }
    Partita *p = trova_partita(id);
    if (p == NULL) {
        invia_a_giocatore(i, "ERR NO_SUCH_GAME\n");
        return;
    }
    if (p->creatore == i) {
        invia_a_giocatore(i, "ERR OWN_GAME\n");
        return;
    }
    if (p->stato != IN_ATTESA) {
        invia_a_giocatore(i, "ERR GAME_NOT_AVAILABLE\n");
        return;
    }
    if (p->n_richieste >= MAX_RICHIESTE) {
        invia_a_giocatore(i, "ERR REQUESTS_FULL\n");
        return;
    }

    /* Tutto in regola: la richiesta va in fondo alla lista */
    p->richieste[p->n_richieste++] = i;
    giocatori[i].richiesta_id = id;
    invia_a_giocatore(i, "OK\n");

    char msg[64];
    snprintf(msg, sizeof(msg), "JOIN_REQUEST %d %s\n", id, giocatori[i].nome);
    invia_a_giocatore(p->creatore, msg);

    /* Conferma al richiedente: la richiesta è registrata (il client la mostra solo ora) */
    snprintf(msg, sizeof(msg), "JOIN_SENT %d %s\n", id, giocatori[p->creatore].nome);
    invia_a_giocatore(i, msg);
}

/* CANCEL_JOIN <id>: il giocatore ritira la sua richiesta per la partita <id>.
   Lui e il creatore ricevono JOIN_CANCELLED <id> <nome>. */
static void cmd_cancel_join(int i, const char *argomenti) {
    int id = leggi_id(argomenti);
    if (id <= 0) {
        invia_a_giocatore(i, "ERR BAD_ARGS CANCEL_JOIN vuole l'ID della partita\n");
        return;
    }
    /* La richiesta deve esistere ed essere proprio per questa partita
       (potrebbe essere già stata accettata o rifiutata nel frattempo) */
    Partita *p = (giocatori[i].richiesta_id == id) ? trova_partita(id) : NULL;
    if (p == NULL || !togli_richiesta(p, i)) {
        invia_a_giocatore(i, "ERR NO_SUCH_REQUEST\n");
        return;
    }
    invia_a_giocatore(i, "OK\n");

    char msg[64];
    snprintf(msg, sizeof(msg), "JOIN_CANCELLED %d %s\n", id, giocatori[i].nome);
    invia_a_giocatore(i, msg);            // conferma a chi annulla
    invia_a_giocatore(p->creatore, msg);  // il creatore toglie la richiesta dalla sua lista
}

/* CANCEL_GAME <id>: il creatore cancella una sua partita IN_ATTESA.
   Chi aveva chiesto di entrare riceve REJECTED, tutti (creatore compreso) GAME_REMOVED. */
static void cmd_cancel_game(int i, const char *argomenti) {
    int id = leggi_id(argomenti);
    if (id <= 0) {
        invia_a_giocatore(i, "ERR BAD_ARGS CANCEL_GAME vuole l'ID della partita\n");
        return;
    }
    Partita *p = trova_partita(id);
    if (p == NULL) {
        invia_a_giocatore(i, "ERR NO_SUCH_GAME\n");
        return;
    }
    if (p->creatore != i) {
        invia_a_giocatore(i, "ERR NOT_CREATOR\n");
        return;
    }
    if (p->stato != IN_ATTESA) {
        invia_a_giocatore(i, "ERR GAME_NOT_AVAILABLE\n");
        return;
    }
    invia_a_giocatore(i, "OK\n");
    cancella_partita_in_attesa(p, NESSUNO);   // REJECTED ai richiedenti, GAME_REMOVED a tutti
}

/* Divide "<id> <nome>" (argomenti di ACCEPT e REJECT) e trova la richiesta.
   Se va tutto bene restituisce la partita e mette in *richiedente l'indice
   del giocatore; altrimenti invia l'errore giusto e restituisce NULL. */
static Partita *trova_richiesta(int i, char *argomenti, int *richiedente) {
    char *nome = strchr(argomenti, ' ');
    if (nome == NULL || strchr(nome + 1, ' ') != NULL) {
        invia_a_giocatore(i, "ERR BAD_ARGS servono l'ID della partita e il nome\n");
        return NULL;
    }
    *nome = '\0';   // argomenti ora contiene solo l'ID
    nome++;

    int id = leggi_id(argomenti);
    if (id <= 0) {
        invia_a_giocatore(i, "ERR BAD_ARGS ID della partita non valido\n");
        return NULL;
    }
    Partita *p = trova_partita(id);
    if (p == NULL) {
        invia_a_giocatore(i, "ERR NO_SUCH_GAME\n");
        return NULL;
    }
    if (p->creatore != i) {
        invia_a_giocatore(i, "ERR NOT_CREATOR\n");
        return NULL;
    }
    if (p->stato != IN_ATTESA) {
        invia_a_giocatore(i, "ERR GAME_NOT_AVAILABLE\n");
        return NULL;
    }
    /* Ricerca del nome nella lista delle richieste di questa partita */
    for (int r = 0; r < p->n_richieste; r++) {
        if (strcmp(giocatori[p->richieste[r]].nome, nome) == 0) {
            *richiedente = p->richieste[r];
            return p;
        }
    }
    invia_a_giocatore(i, "ERR NO_SUCH_REQUEST\n");
    return NULL;
}

/* REJECT <id> <nome>: il creatore rifiuta la richiesta di <nome> per la partita <id>. */
static void cmd_reject(int i, char *argomenti) {
    int j;
    Partita *p = trova_richiesta(i, argomenti, &j);
    if (p == NULL) return;   // errore già inviato

    togli_richiesta(p, j);
    invia_a_giocatore(i, "OK\n");

    char msg[32];
    snprintf(msg, sizeof(msg), "REJECTED %d\n", p->id);
    invia_a_giocatore(j, msg);
}

/* ACCEPT <id> <nome>: il creatore accetta <nome> e la partita <id> inizia. */
static void cmd_accept(int i, char *argomenti) {
    lascia_partita_finita(i);
    if (giocatori[i].partita_id != 0) {
        invia_a_giocatore(i, "ERR ALREADY_IN_GAME\n");
        return;
    }
    int j;
    Partita *p = trova_richiesta(i, argomenti, &j);
    if (p == NULL) return;   // errore già inviato

    partita_inizia(p, j);    // OK, ACCEPTED, START, BOARD, TURN, GAME_BUSY, ...
}

/* MOVE <colonna>: mette una pedina. Se la mossa è valida non risponde OK:
   invia BOARD e TURN, oppure BOARD e RESULT se la partita finisce. */
static void cmd_move(int i, const char *argomenti) {
    int colonna = leggi_id(argomenti);   // -1 se non è un numero
    if (colonna < 0) {
        invia_a_giocatore(i, "ERR BAD_ARGS MOVE vuole il numero della colonna\n");
        return;
    }
    Partita *p = (giocatori[i].partita_id != 0) ? trova_partita(giocatori[i].partita_id) : NULL;
    if (p == NULL || p->stato != IN_CORSO) {
        invia_a_giocatore(i, "ERR NOT_PLAYING\n");
        return;
    }
    if (p->turno != i) {
        invia_a_giocatore(i, "ERR NOT_YOUR_TURN\n");
        return;
    }

    char pedina = (i == p->creatore) ? 'R' : 'G';
    int riga = gioco_cadi(p->griglia, colonna, pedina);
    if (riga == COLONNA_NON_VALIDA) {
        invia_a_giocatore(i, "ERR BAD_COLUMN\n");
        return;
    }
    if (riga == COLONNA_PIENA) {
        invia_a_giocatore(i, "ERR COLUMN_FULL\n");
        return;
    }

    if (gioco_vittoria(p->griglia, riga, colonna)) {
        p->turno = NESSUNO;
        partita_invia_stato(p);          // BOARD (senza TURN: non tocca più a nessuno)

        /* WIN_LINE: le 4 pedine vincenti, così il client le può evidenziare */
        int fila[4][2];
        if (gioco_fila_vincente(p->griglia, riga, colonna, fila)) {
            char msg[64];
            snprintf(msg, sizeof(msg), "WIN_LINE %d %d %d %d %d %d %d %d\n",
                     fila[0][0], fila[0][1], fila[1][0], fila[1][1],
                     fila[2][0], fila[2][1], fila[3][0], fila[3][1]);
            invia_ai_giocatori(p, msg);
        }
        partita_termina(p, i);           // RESULT WIN / LOSE, GAME_OVER agli altri
    } else if (gioco_griglia_piena(p->griglia)) {
        p->turno = NESSUNO;
        partita_invia_stato(p);
        partita_termina(p, NESSUNO);     // RESULT DRAW
    } else {
        p->turno = partita_altro(p, i);  // passa il turno
        partita_invia_stato(p);          // BOARD e TURN
    }
}

/* REMATCH YES | REMATCH NO: risposta alla fine di una partita. */
static void cmd_rematch(int i, const char *argomenti) {
    Partita *p = (giocatori[i].partita_id != 0) ? trova_partita(giocatori[i].partita_id) : NULL;
    if (p == NULL || p->stato != TERMINATA) {
        invia_a_giocatore(i, "ERR NO_REMATCH_PENDING\n");
        return;
    }
    if (strcmp(argomenti, "NO") == 0) {
        invia_a_giocatore(i, "OK\n");
        partita_abbandona(i);   // l'altro riceve OPPONENT_LEFT, la partita si chiude
        return;
    }
    if (strcmp(argomenti, "YES") != 0) {
        invia_a_giocatore(i, "ERR BAD_ARGS REMATCH vuole YES o NO\n");
        return;
    }

    invia_a_giocatore(i, "OK\n");
    if (i == p->creatore) p->rivincita_creatore = true;
    else                  p->rivincita_avversario = true;

    if (p->rivincita_creatore && p->rivincita_avversario) {
        partita_ricomincia(p);   // START, BOARD, TURN ai due, GAME_BUSY agli altri
    }
}

/* LEAVE: il giocatore lascia la sua partita restando collegato.
   Durante una partita IN_CORSO l'avversario vince a tavolino;
   a partita TERMINATA vale come REMATCH NO (vedi PROTOCOLLO.md). */
static void cmd_leave(int i) {
    if (giocatori[i].partita_id == 0) {
        invia_a_giocatore(i, "ERR NOT_PLAYING\n");
        return;
    }
    invia_a_giocatore(i, "OK\n");
    partita_abbandona(i);   // OPPONENT_LEFT (e RESULT WIN) all'altro, la partita si chiude
}

/* true per i comandi che esistono ma richiedono il LOGIN */
static bool comando_dopo_login(const char *comando) {
    const char *elenco[] = { "CREATE", "LIST", "JOIN", "ACCEPT", "REJECT", "MOVE", "REMATCH", "LEAVE", "CANCEL_JOIN", "CANCEL_GAME" };
    for (size_t k = 0; k < sizeof(elenco) / sizeof(elenco[0]); k++)
        if (strcmp(comando, elenco[k]) == 0) return true;
    return false;
}

/* QUIT: il server risponde OK; poi il thread chiude la connessione. */
static bool cmd_quit(int i) {
    invia_a_giocatore(i, "OK\n");
    return false;   // false = disconnetti il client
}

/* Vedi comandi.h. Il comando viene eseguito tutto con mutex_stato preso. */
bool esegui_comando(int indice, char *riga) {
    /* 1. La riga si divide in comando e argomenti al primo spazio.
          "LOGIN ada" -> comando = "LOGIN", argomenti = "ada"   */
    char *comando = riga;
    char *argomenti = strchr(riga, ' ');   // puntatore al primo spazio (NULL se non c'è)
    if (argomenti != NULL) {
        *argomenti = '\0';                 // lo spazio diventa la fine della stringa del comando
        argomenti++;                       // gli argomenti iniziano dopo lo spazio
    } else {
        argomenti = "";                    // nessun argomento
    }

    /* 2. Riga vuota (es. Invio premuto per sbaglio): viene ignorata */
    if (comando[0] == '\0') return true;

    bool continua = true;
    pthread_mutex_lock(&mutex_stato);

    /* 3. Esecuzione in base al comando */
    if (strcmp(comando, "QUIT") == 0) {
        continua = cmd_quit(indice);
    } else if (strcmp(comando, "LOGIN") == 0) {
        cmd_login(indice, argomenti);
    } else if (!comando_dopo_login(comando)) {
        /* Comando sconosciuto */
        invia_a_giocatore(indice, "ERR UNKNOWN_COMMAND\n");
    } else if (!loggato(indice)) {
        /* Comando esistente, ma serve prima il LOGIN */
        invia_a_giocatore(indice, "ERR NOT_LOGGED\n");
    } else if (strcmp(comando, "CREATE") == 0 || strcmp(comando, "LIST") == 0) {
        if (argomenti[0] != '\0') {
            invia_a_giocatore(indice, "ERR BAD_ARGS il comando non vuole argomenti\n");
        } else if (strcmp(comando, "CREATE") == 0) {
            cmd_create(indice);
        } else {
            cmd_list(indice);
        }
    } else if (strcmp(comando, "JOIN") == 0) {
        cmd_join(indice, argomenti);
    } else if (strcmp(comando, "CANCEL_JOIN") == 0) {
        cmd_cancel_join(indice, argomenti);
    } else if (strcmp(comando, "CANCEL_GAME") == 0) {
        cmd_cancel_game(indice, argomenti);
    } else if (strcmp(comando, "ACCEPT") == 0) {
        cmd_accept(indice, argomenti);
    } else if (strcmp(comando, "REJECT") == 0) {
        cmd_reject(indice, argomenti);
    } else if (strcmp(comando, "MOVE") == 0) {
        cmd_move(indice, argomenti);
    } else if (strcmp(comando, "REMATCH") == 0) {
        cmd_rematch(indice, argomenti);
    } else if (strcmp(comando, "LEAVE") == 0) {
        if (argomenti[0] != '\0') {
            invia_a_giocatore(indice, "ERR BAD_ARGS il comando non vuole argomenti\n");
        } else {
            cmd_leave(indice);
        }
    }

    pthread_mutex_unlock(&mutex_stato);
    return continua;
}
