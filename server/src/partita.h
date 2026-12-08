/*
 * partita.h - Lo svolgimento di una partita: inizio, fine, rivincita, abbandono.
 * Qui si cambiano gli stati della partita e si mandano i messaggi giusti
 * ai due giocatori e agli altri client.
 * Le regole pure di Forza 4 (caduta, vittoria, pareggio) sono in gioco.c.
 *
 * Tutte queste funzioni vanno chiamate con mutex_stato già preso.
 */
#ifndef PARTITA_H
#define PARTITA_H

#include "stato.h"

/* L'altro giocatore della partita (il creatore se i è l'avversario, e viceversa). */
int partita_altro(const Partita *p, int i);

/* Il creatore ha accettato "avversario": la partita passa a IN_CORSO.
   Invia OK al creatore e ACCEPTED all'avversario, respinge le altre richieste,
   cancella le altre partite in attesa dei due, ritira l'eventuale richiesta di JOIN
   del creatore, poi invia START, BOARD e TURN ai due e GAME_BUSY agli altri. */
void partita_inizia(Partita *p, int avversario);

/* Invia ai due giocatori la griglia (BOARD) e di chi è il turno (TURN YOU / TURN OPP). */
void partita_invia_stato(const Partita *p);

/* Fine della partita: vincitore = indice del giocatore, oppure NESSUNO per il pareggio.
   La partita passa a TERMINATA: RESULT ai due, GAME_OVER agli altri. */
void partita_termina(Partita *p, int vincitore);

/* Entrambi hanno risposto REMATCH YES: griglia azzerata, si riparte (IN_CORSO).
   Muove per primo chi nella manche precedente era secondo. */
void partita_ricomincia(Partita *p);

/* Il giocatore i lascia la sua partita (disconnessione, LEAVE, REMATCH NO, oppure
   CREATE/JOIN/ACCEPT mentre la rivincita è in sospeso).
   - Se la partita era IN_CORSO: l'altro vince a tavolino (OPPONENT_LEFT, RESULT WIN)
     e gli altri ricevono GAME_OVER.
   - Se era TERMINATA: l'altro riceve OPPONENT_LEFT.
   In entrambi i casi la partita viene chiusa: i due tornano liberi e
   gli altri ricevono GAME_REMOVED. Non fa nulla se i non è in una partita. */
void partita_abbandona(int i);

#endif
