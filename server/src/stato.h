/*
 * stato.h - Dati condivisi tra tutti i thread del server:
 * i giocatori collegati, le partite e il mutex che li protegge.
 * Qui ci sono solo le dichiarazioni; il codice è in stato.c.
 */
#ifndef STATO_H
#define STATO_H

#include <stdbool.h>   // bool, true, false
#include <pthread.h>   // pthread_mutex_t

#include "gioco.h"     // RIGHE, COLONNE, Griglia

#define MAX_GIOCATORI 64   // client collegati contemporaneamente
#define MAX_PARTITE   64   // partite esistenti contemporaneamente
#define MAX_RICHIESTE 20   // richieste di JOIN per partita (vedi PROTOCOLLO.md)
#define MAX_CREATE    5    // partite IN_ATTESA create da uno stesso giocatore (vedi PROTOCOLLO.md)
#define LUNG_NOME     16   // lunghezza massima del nome (vedi PROTOCOLLO.md)
#define NESSUNO      (-1)  // indice "vuoto" negli array

/* Stati di una partita, come in PROTOCOLLO.md.
   CREATA dura solo dentro cmd_create: la partita passa subito a IN_ATTESA. */
typedef enum { CREATA, IN_ATTESA, IN_CORSO, TERMINATA } StatoPartita;

/* Un client collegato. Il posto è libero quando occupato == false. */
typedef struct {
    bool occupato;               // true se questo posto dell'array è in uso
    int  fd;                     // socket del client
    char nome[LUNG_NOME + 1];    // nome scelto con LOGIN ("" finché non lo fa); +1 per '\0'
    int  partita_id;             // ID della partita che sta giocando (0 = nessuna).
                                 // Resta impostato anche a fine partita, finché non
                                 // risponde alla rivincita (vedi PROTOCOLLO.md)
    int  richiesta_id;           // ID della partita a cui ha chiesto JOIN (0 = nessuna).
                                 // Una sola richiesta alla volta (vedi PROTOCOLLO.md)
} Giocatore;

/* Una partita. Il posto è libero quando occupata == false. */
typedef struct {
    bool occupata;               // true se questo posto dell'array è in uso
    int  id;                     // identificativo univoco (1, 2, 3, ...)
    StatoPartita stato;          // stato attuale (vedi sopra)
    int  creatore;               // indice in giocatori[] del creatore
    int  avversario;             // indice in giocatori[] dell'avversario (NESSUNO se manca)
    int  turno;                  // indice in giocatori[] di chi deve muovere (NESSUNO se non si gioca)
    int  primo;                  // chi ha mosso per primo in questa manche (nella rivincita inizia l'altro)
    bool rivincita_creatore;     // il creatore ha risposto REMATCH YES
    bool rivincita_avversario;   // l'avversario ha risposto REMATCH YES
    Griglia griglia;                       // '.' vuota, 'R' / 'G' pedine (vedi gioco.h)
    int  richieste[MAX_RICHIESTE];         // indici in giocatori[] di chi ha chiesto JOIN
    int  n_richieste;                      // quante richieste ci sono nella lista
} Partita;

/* Le variabili globali sono definite in stato.c.
   "extern" dice: esistono, ma da un'altra parte. */
extern Giocatore giocatori[MAX_GIOCATORI];
extern Partita   partite[MAX_PARTITE];
extern int       prossimo_id_partita;
extern pthread_mutex_t mutex_stato;

/* Registra un nuovo client in un posto libero.
   Restituisce l'indice in giocatori[], oppure NESSUNO se il server è pieno.
   Prende e rilascia il mutex da sola. */
int  aggiungi_giocatore(int fd);

/* Libera il posto di un client che si è disconnesso e sistema le partite
   che lo riguardano (vedi PROTOCOLLO.md, "Disconnessione").
   Prende e rilascia il mutex da sola. */
void rimuovi_giocatore(int indice);

/* ------------------------------------------------------------------
   Le funzioni qui sotto vanno chiamate SOLO con mutex_stato già preso.
   ------------------------------------------------------------------ */

/* true se il giocatore ha già fatto LOGIN */
bool loggato(int indice);

/* Nome dello stato come scritto nel protocollo ("IN_ATTESA", ...) */
const char *nome_stato(StatoPartita stato);

/* Cerca una partita esistente per ID. Restituisce NULL se non c'è. */
Partita *trova_partita(int id);

/* Cerca un giocatore collegato (con LOGIN fatto) per nome.
   Restituisce il suo indice in giocatori[], oppure NESSUNO. */
int trova_giocatore(const char *nome);

/* Toglie il giocatore dalla lista delle richieste di JOIN della partita
   e azzera la sua richiesta_id. Restituisce true se c'era. */
bool togli_richiesta(Partita *p, int indice);

/* Invio dei messaggi (il messaggio deve finire con '\n').
   Se l'invio a un client fallisce, la sua connessione viene chiusa con shutdown
   e il suo thread fa la pulizia (vedi stato.c). */
void invia_a_giocatore(int indice, const char *msg);          // a un solo giocatore
void invia_ai_giocatori(const Partita *p, const char *msg);   // ai due giocatori di una partita
void invia_a_tutti(const char *msg, int escluso1, int escluso2); // a tutti i loggati, tranne gli esclusi (NESSUNO = nessuno)

/* Cancella una partita IN_ATTESA: i richiedenti ricevono REJECTED <id>, poi tutti
   i client loggati (creatore e richiedenti compresi) ricevono GAME_REMOVED <id>.
   "escluso" non riceve nulla (per esempio il creatore che si sta disconnettendo);
   NESSUNO = nessuno escluso. */
void cancella_partita_in_attesa(Partita *p, int escluso);

#endif
