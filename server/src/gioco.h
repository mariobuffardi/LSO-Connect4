/*
 * gioco.h - Le regole di Forza 4, e nient'altro.
 * Queste funzioni non sanno niente di rete, thread o mutex:
 * lavorano solo su una griglia di caratteri. Per questo si possono
 * provare da sole (vedi test/test_gioco.c, comando "make test").
 */
#ifndef GIOCO_H
#define GIOCO_H

#include <stdbool.h>   // bool

#define RIGHE    6
#define COLONNE  7
#define VUOTA    '.'   // casella vuota; le pedine sono 'R' e 'G'

/* La griglia: griglia[0] è la riga in ALTO, griglia[RIGHE-1] quella in basso.
   È lo stesso ordine del messaggio BOARD (riga per riga, dall'alto). */
typedef char Griglia[RIGHE][COLONNE];

/* Risultati di gioco_cadi() quando la mossa non si può fare */
#define COLONNA_NON_VALIDA (-1)   // colonna fuori da 0..COLONNE-1
#define COLONNA_PIENA      (-2)   // colonna già piena

/* Mette VUOTA in tutte le caselle. */
void gioco_svuota(Griglia g);

/* Fa cadere una pedina nella colonna: si ferma nella casella libera più in basso.
   Restituisce la riga in cui è finita, oppure COLONNA_NON_VALIDA / COLONNA_PIENA. */
int gioco_cadi(Griglia g, int colonna, char pedina);

/* true se la pedina in (riga, colonna) fa parte di quattro (o più) pedine
   uguali in fila: orizzontale, verticale o una delle due diagonali.
   Basta controllare l'ultima pedina messa: una nuova fila può nascere solo da lì. */
bool gioco_vittoria(const Griglia g, int riga, int colonna);

/* Le 4 caselle della fila vincente che passa per (riga, colonna):
   le scrive in fila[k][0] (riga) e fila[k][1] (colonna), in ordine lungo la fila.
   Se la fila è più lunga di 4, sceglie 4 caselle che comprendono (riga, colonna).
   Restituisce false se in (riga, colonna) non c'è una vittoria. */
bool gioco_fila_vincente(const Griglia g, int riga, int colonna, int fila[4][2]);

/* true se non c'è più nessuna casella vuota (pareggio, se nessuno ha vinto). */
bool gioco_griglia_piena(const Griglia g);

/* Scrive la griglia come 42 caratteri (riga per riga, dall'alto) seguiti da '\0',
   come nel messaggio BOARD. "testo" deve avere almeno RIGHE*COLONNE+1 posti. */
void gioco_in_testo(const Griglia g, char *testo);

#endif
