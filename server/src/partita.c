/*
 * partita.c - Lo svolgimento di una partita: inizio, fine, rivincita, abbandono.
 * Tutte le funzioni vanno chiamate con mutex_stato già preso.
 */
#include <stdio.h>    // snprintf

#include "partita.h"

int partita_altro(const Partita *p, int i) {
    return (i == p->creatore) ? p->avversario : p->creatore;
}

/* Colore delle pedine: il creatore gioca R, l'avversario G (vedi PROTOCOLLO.md) */
static char pedina_di(const Partita *p, int i) {
    return (i == p->creatore) ? 'R' : 'G';
}

/* Prepara una nuova manche: griglia vuota, IN_CORSO, muove "primo".
   Invia START, BOARD e TURN ai due giocatori e GAME_BUSY agli altri. */
static void avvia_manche(Partita *p, int primo) {
    gioco_svuota(p->griglia);
    p->stato = IN_CORSO;
    p->primo = primo;
    p->turno = primo;
    p->rivincita_creatore = false;
    p->rivincita_avversario = false;

    char msg[64];
    /* START <id> <colore> <avversario>: ognuno riceve il suo colore e il nome dell'altro */
    snprintf(msg, sizeof(msg), "START %d %c %s\n", p->id, pedina_di(p, p->creatore),
             giocatori[p->avversario].nome);
    invia_a_giocatore(p->creatore, msg);
    snprintf(msg, sizeof(msg), "START %d %c %s\n", p->id, pedina_di(p, p->avversario),
             giocatori[p->creatore].nome);
    invia_a_giocatore(p->avversario, msg);
    partita_invia_stato(p);

    snprintf(msg, sizeof(msg), "GAME_BUSY %d\n", p->id);
    invia_a_tutti(msg, p->creatore, p->avversario);
}

void partita_inizia(Partita *p, int avversario) {
    int creatore = p->creatore;
    char msg[64];

    /* 0. Prima la risposta al comando: OK al creatore, ACCEPTED all'avversario */
    invia_a_giocatore(creatore, "OK\n");
    snprintf(msg, sizeof(msg), "ACCEPTED %d\n", p->id);
    invia_a_giocatore(avversario, msg);

    /* 1. Tolgo l'avversario dalla lista: ora è un giocatore, non un richiedente */
    togli_richiesta(p, avversario);

    /* 2. Tutti gli altri richiedenti vengono respinti */
    snprintf(msg, sizeof(msg), "REJECTED %d\n", p->id);
    for (int r = 0; r < p->n_richieste; r++) {
        giocatori[p->richieste[r]].richiesta_id = 0;
        invia_a_giocatore(p->richieste[r], msg);
    }
    p->n_richieste = 0;

    /* 3. Una sola partita attiva per giocatore: le altre partite IN_ATTESA
          create dai due vengono cancellate (GAME_REMOVED, REJECTED ai richiedenti) */
    for (int k = 0; k < MAX_PARTITE; k++) {
        Partita *q = &partite[k];
        if (q != p && q->occupata && q->stato == IN_ATTESA
                && (q->creatore == creatore || q->creatore == avversario)) {
            cancella_partita_in_attesa(q, NESSUNO);
        }
    }

    /* 4. Se il creatore aveva chiesto di entrare in un'altra partita, la richiesta
          viene ritirata (l'avversario l'aveva per questa, già tolta al punto 1) */
    if (giocatori[creatore].richiesta_id != 0) {
        Partita *q = trova_partita(giocatori[creatore].richiesta_id);
        if (q != NULL && togli_richiesta(q, creatore)) {
            snprintf(msg, sizeof(msg), "JOIN_CANCELLED %d %s\n", q->id, giocatori[creatore].nome);
            invia_a_giocatore(q->creatore, msg);
        }
        giocatori[creatore].richiesta_id = 0;
    }

    /* 5. La partita inizia: il creatore muove per primo */
    p->avversario = avversario;
    giocatori[creatore].partita_id = p->id;
    giocatori[avversario].partita_id = p->id;

    avvia_manche(p, creatore);
}

void partita_invia_stato(const Partita *p) {
    char msg[RIGHE * COLONNE + 16];
    char griglia[RIGHE * COLONNE + 1];
    gioco_in_testo(p->griglia, griglia);
    snprintf(msg, sizeof(msg), "BOARD %s\n", griglia);
    invia_ai_giocatori(p, msg);

    if (p->turno != NESSUNO) {
        invia_a_giocatore(p->turno, "TURN YOU\n");
        invia_a_giocatore(partita_altro(p, p->turno), "TURN OPP\n");
    }
}

void partita_termina(Partita *p, int vincitore) {
    p->stato = TERMINATA;
    p->turno = NESSUNO;
    p->rivincita_creatore = false;
    p->rivincita_avversario = false;

    if (vincitore == NESSUNO) {
        invia_ai_giocatori(p, "RESULT DRAW\n");
    } else {
        invia_a_giocatore(vincitore, "RESULT WIN\n");
        invia_a_giocatore(partita_altro(p, vincitore), "RESULT LOSE\n");
    }

    char msg[32];
    snprintf(msg, sizeof(msg), "GAME_OVER %d\n", p->id);
    invia_a_tutti(msg, p->creatore, p->avversario);
}

void partita_ricomincia(Partita *p) {
    /* Inizia chi la volta scorsa era secondo */
    avvia_manche(p, partita_altro(p, p->primo));
}

/* Chiude definitivamente una partita: i due tornano liberi, gli altri ricevono
   GAME_REMOVED e il posto nell'array partite[] si libera. */
static void chiudi(Partita *p) {
    if (giocatori[p->creatore].partita_id == p->id) giocatori[p->creatore].partita_id = 0;
    if (giocatori[p->avversario].partita_id == p->id) giocatori[p->avversario].partita_id = 0;

    char msg[32];
    snprintf(msg, sizeof(msg), "GAME_REMOVED %d\n", p->id);
    invia_a_tutti(msg, p->creatore, p->avversario);

    p->occupata = false;
}

void partita_abbandona(int i) {
    if (giocatori[i].partita_id == 0) return;
    Partita *p = trova_partita(giocatori[i].partita_id);
    if (p == NULL) {
        giocatori[i].partita_id = 0;
        return;
    }
    int altro = partita_altro(p, i);

    if (p->stato == IN_CORSO) {
        /* Vittoria a tavolino per chi resta */
        invia_a_giocatore(altro, "OPPONENT_LEFT\n");
        invia_a_giocatore(altro, "RESULT WIN\n");
        char msg[32];
        snprintf(msg, sizeof(msg), "GAME_OVER %d\n", p->id);
        invia_a_tutti(msg, p->creatore, p->avversario);
    } else {
        /* Partita già finita: niente rivincita */
        invia_a_giocatore(altro, "OPPONENT_LEFT\n");
    }
    chiudi(p);
}
