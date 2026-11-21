/*
 * comandi.c - Riconoscimento ed esecuzione dei comandi ricevuti dai client.
 * Formato di una riga (vedi PROTOCOLLO.md): COMANDO [argomenti separati da spazio]
 *
 * Ogni comando viene eseguito con mutex_stato preso, dall'inizio alla fine:
 * controlli, modifiche allo stato e messaggi inviati avvengono "tutti insieme",
 * senza che un altro thread possa cambiare i dati nel mezzo.
 */
#include <ctype.h>    // isalnum
#include <stdio.h>    // snprintf
#include <string.h>   // strchr, strcmp, strlen, strcpy

#include "comandi.h"
#include "stato.h"    // giocatori[], partite[], funzioni di invio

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

/* CREATE: nuova partita IN_ATTESA, annunciata a tutti con NEW_GAME. */
static void cmd_create(int i) {
    if (giocatori[i].partita_id != 0) {
        invia_a_giocatore(i, "ERR ALREADY_IN_GAME\n");
        return;
    }

    /* Cerco un posto libero nell'array delle partite */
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
    p->n_richieste = 0;
    for (int r = 0; r < RIGHE; r++)
        for (int c = 0; c < COLONNE; c++)
            p->griglia[r][c] = '.';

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

/* QUIT: il server risponde OK; poi il thread chiude la connessione. */
static bool cmd_quit(int i) {
    invia_a_giocatore(i, "OK\n");
    return false;   // false = disconnetti il client
}

bool esegui_comando(int indice, char *riga) {
    /* 1. Divido la riga in comando e argomenti al primo spazio.
          "LOGIN ada" -> comando = "LOGIN", argomenti = "ada"   */
    char *comando = riga;
    char *argomenti = strchr(riga, ' ');   // puntatore al primo spazio (NULL se non c'è)
    if (argomenti != NULL) {
        *argomenti = '\0';                 // al posto dello spazio metto la fine della stringa
        argomenti++;                       // gli argomenti iniziano dopo lo spazio
    } else {
        argomenti = "";                    // nessun argomento
    }

    /* 2. Riga vuota (es. Invio premuto per sbaglio): la ignoro */
    if (comando[0] == '\0') return true;

    bool continua = true;
    pthread_mutex_lock(&mutex_stato);

    /* 3. Scelgo cosa fare in base al comando */
    if (strcmp(comando, "QUIT") == 0) {
        continua = cmd_quit(indice);
    } else if (strcmp(comando, "LOGIN") == 0) {
        cmd_login(indice, argomenti);
    } else if (strcmp(comando, "CREATE") == 0 || strcmp(comando, "LIST") == 0) {
        /* Comandi che richiedono il LOGIN */
        if (!loggato(indice)) {
            invia_a_giocatore(indice, "ERR NOT_LOGGED\n");
        } else if (argomenti[0] != '\0') {
            invia_a_giocatore(indice, "ERR BAD_ARGS il comando non vuole argomenti\n");
        } else if (strcmp(comando, "CREATE") == 0) {
            cmd_create(indice);
        } else {
            cmd_list(indice);
        }
    } else {
        /* Comando sconosciuto (JOIN, ACCEPT, MOVE, ... arriveranno con la logica di gioco) */
        invia_a_giocatore(indice, "ERR UNKNOWN_COMMAND\n");
    }

    pthread_mutex_unlock(&mutex_stato);
    return continua;
}
