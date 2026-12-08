/*
 * stato.c - Dati condivisi tra i thread, mutex, ingresso e uscita dei giocatori
 *           e funzioni di invio dei messaggi.
 */
#include <stdio.h>       // snprintf
#include <string.h>      // memmove, strcmp
#include <sys/socket.h>  // shutdown

#include "stato.h"
#include "rete.h"        // invia_tutto
#include "partita.h"     // partita_abbandona

/* Stato condiviso tra tutti i thread.
   Gli array globali partono azzerati: tutti i posti sono liberi (false). */
Giocatore giocatori[MAX_GIOCATORI];
Partita   partite[MAX_PARTITE];
int       prossimo_id_partita = 1;   // gli ID non vengono mai riutilizzati

/* Un solo mutex protegge giocatori[], partite[] e prossimo_id_partita.
   Regola: si prende prima di leggere o scrivere questi dati, si rilascia a operazione finita,
   e non lo si tiene mai mentre si aspetta la rete (recv).
   Anche gli INVII ai client avvengono con il mutex preso: così due thread non
   scrivono mai nello stesso momento sullo stesso socket (i messaggi non si
   mescolano) e tutti i client ricevono gli avvisi nello stesso ordine. */
pthread_mutex_t mutex_stato = PTHREAD_MUTEX_INITIALIZER;

/* Registra un nuovo client in un posto libero.
   Restituisce l'indice in giocatori[], oppure NESSUNO se il server è pieno. */
int aggiungi_giocatore(int fd) {
    int indice = NESSUNO;
    pthread_mutex_lock(&mutex_stato);
    for (int i = 0; i < MAX_GIOCATORI; i++) {
        if (!giocatori[i].occupato) {
            giocatori[i].occupato = true;
            giocatori[i].fd = fd;
            giocatori[i].nome[0] = '\0';     // non ha ancora fatto LOGIN
            giocatori[i].partita_id = 0;
            giocatori[i].richiesta_id = 0;
            indice = i;
            break;
        }
    }
    pthread_mutex_unlock(&mutex_stato);
    return indice;
}

/* Toglie il giocatore dalla lista delle richieste di JOIN di una partita
   e azzera la sua richiesta_id. Restituisce true se c'era. */
bool togli_richiesta(Partita *p, int indice) {
    for (int r = 0; r < p->n_richieste; r++) {
        if (p->richieste[r] == indice) {
            /* le richieste successive scalano indietro di un posto */
            memmove(&p->richieste[r], &p->richieste[r + 1],
                    (size_t)(p->n_richieste - r - 1) * sizeof(int));
            p->n_richieste--;
            giocatori[indice].richiesta_id = 0;
            return true;
        }
    }
    return false;
}

/* Libera il posto di un client che si è disconnesso e sistema le partite
   e le richieste che lo riguardano. */
void rimuovi_giocatore(int indice) {
    char msg[64];
    pthread_mutex_lock(&mutex_stato);

    /* Se stava giocando (o aspettava la rivincita): vittoria a tavolino
       per l'avversario, oppure fine della rivincita */
    partita_abbandona(indice);

    for (int k = 0; k < MAX_PARTITE; k++) {
        Partita *p = &partite[k];
        if (!p->occupata) continue;

        if (p->creatore == indice && p->stato == IN_ATTESA) {
            /* Era il creatore di una partita in attesa: la partita viene rimossa */
            cancella_partita_in_attesa(p, indice);
        } else if (togli_richiesta(p, indice)) {
            /* Aveva chiesto di entrare in questa partita: la richiesta viene ritirata */
            snprintf(msg, sizeof(msg), "JOIN_CANCELLED %d %s\n", p->id, giocatori[indice].nome);
            invia_a_giocatore(p->creatore, msg);
        }
    }

    giocatori[indice].occupato = false;
    giocatori[indice].fd = -1;
    giocatori[indice].nome[0] = '\0';   // il nome torna libero
    giocatori[indice].partita_id = 0;
    giocatori[indice].richiesta_id = 0;
    pthread_mutex_unlock(&mutex_stato);
}

/* ---------------- Funzioni da chiamare con mutex_stato preso ---------------- */

bool loggato(int indice) {
    return giocatori[indice].nome[0] != '\0';
}

const char *nome_stato(StatoPartita stato) {
    switch (stato) {
        case CREATA:    return "CREATA";
        case IN_ATTESA: return "IN_ATTESA";
        case IN_CORSO:  return "IN_CORSO";
        case TERMINATA: return "TERMINATA";
    }
    return "?";
}

int trova_giocatore(const char *nome) {
    for (int k = 0; k < MAX_GIOCATORI; k++)
        if (giocatori[k].occupato && loggato(k) && strcmp(giocatori[k].nome, nome) == 0)
            return k;
    return NESSUNO;
}

Partita *trova_partita(int id) {
    for (int k = 0; k < MAX_PARTITE; k++)
        if (partite[k].occupata && partite[k].id == id)
            return &partite[k];
    return NULL;
}

void invia_a_giocatore(int indice, const char *msg) {
    if (indice == NESSUNO || !giocatori[indice].occupato) return;
    /* Se l'invio fallisce, il client è caduto oppure non legge da troppo tempo
       (timeout di invio, vedi main.c). In entrambi i casi la connessione non è
       più affidabile: il messaggio potrebbe essere arrivato a metà.
       shutdown() chiude la linea: il thread del client si sveglia da recv()
       con "connessione chiusa" e fa la pulizia normale (rimuovi_giocatore).
       Il socket NON viene chiuso qui con close(): lo chiude il suo thread. */
    if (invia_tutto(giocatori[indice].fd, msg) < 0) {
        shutdown(giocatori[indice].fd, SHUT_RDWR);
    }
}

void invia_ai_giocatori(const Partita *p, const char *msg) {
    invia_a_giocatore(p->creatore, msg);
    invia_a_giocatore(p->avversario, msg);   // se non c'è (NESSUNO) non fa nulla
}

void invia_a_tutti(const char *msg, int escluso1, int escluso2) {
    for (int i = 0; i < MAX_GIOCATORI; i++) {
        if (!giocatori[i].occupato || !loggato(i)) continue;   // solo chi ha fatto LOGIN
        if (i == escluso1 || i == escluso2) continue;
        invia_a_giocatore(i, msg);
    }
}

void cancella_partita_in_attesa(Partita *p, int escluso) {
    char msg[64];

    /* 1. Chi aveva chiesto di entrare riceve REJECTED */
    snprintf(msg, sizeof(msg), "REJECTED %d\n", p->id);
    for (int r = 0; r < p->n_richieste; r++) {
        giocatori[p->richieste[r]].richiesta_id = 0;   // la sua richiesta non esiste più
        if (p->richieste[r] != escluso)
            invia_a_giocatore(p->richieste[r], msg);
    }

    /* 2. Tutti i client loggati (tranne "escluso") ricevono GAME_REMOVED */
    snprintf(msg, sizeof(msg), "GAME_REMOVED %d\n", p->id);
    invia_a_tutti(msg, escluso, NESSUNO);

    /* 3. Il posto della partita torna libero */
    p->occupata = false;
    p->n_richieste = 0;
}
