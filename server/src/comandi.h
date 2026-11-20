/*
 * comandi.h - Riconoscimento ed esecuzione dei comandi ricevuti dai client.
 */
#ifndef COMANDI_H
#define COMANDI_H

#include <stdbool.h>   // bool

/* Esegue una riga ricevuta dal giocatore al posto "indice" di giocatori[].
   La riga viene modificata (viene spezzata in comando e argomenti).
   Restituisce false se il client va disconnesso (QUIT), true altrimenti. */
bool esegui_comando(int indice, char *riga);

#endif
