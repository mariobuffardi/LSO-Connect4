/*
 * rete.h - Invio dei messaggi e lettura una riga alla volta dal socket.
 */
#ifndef RETE_H
#define RETE_H

#include <stdbool.h>   // bool
#include <stddef.h>    // size_t

/* Invia una stringa completa sul socket fd.
   Restituisce 0 se tutto è stato inviato, -1 se l'invio non è riuscito
   (connessione caduta oppure timeout di invio, vedi main.c). */
int invia_tutto(int fd, const char *msg);

/* ---------------- Lettura una riga alla volta ----------------
   recv() non sa cosa sia una "riga": consegna i byte come arrivano.
   Può dare mezza riga, oppure due righe insieme. Il LettoreRighe
   accumula i byte ricevuti e restituisce una riga completa alla volta. */

#define MAX_RIGA 256   // lunghezza massima di una riga, '\n' escluso (vedi PROTOCOLLO.md)

typedef struct {
    int    fd;                     // socket da cui leggere
    char   dati[MAX_RIGA + 1];     // byte ricevuti e non ancora usati (+1 per il '\n')
    size_t usati;                  // quanti byte di dati[] sono pieni
    bool   scartando;              // true: sto buttando via una riga troppo lunga
} LettoreRighe;

/* Possibili risultati di leggi_riga() */
#define RIGA_OK            1   // in riga[] c'è una riga completa
#define RIGA_CHIUSA        0   // il client ha chiuso la connessione
#define RIGA_ERRORE       (-1) // errore di rete
#define RIGA_TROPPO_LUNGA (-2) // la riga superava MAX_RIGA ed è stata scartata

/* Prepara un lettore vuoto per il socket fd. */
void lettore_init(LettoreRighe *l, int fd);

/* Aspetta una riga completa e la copia in riga[] (senza '\n' finale).
   riga[] deve avere almeno MAX_RIGA + 1 posti. Restituisce uno dei valori RIGA_... */
int leggi_riga(LettoreRighe *l, char *riga);

#endif
