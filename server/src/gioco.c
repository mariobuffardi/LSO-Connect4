/*
 * gioco.c - Le regole di Forza 4: caduta della pedina, vittoria, pareggio.
 */
#include "gioco.h"

void gioco_svuota(Griglia g) {
    for (int r = 0; r < RIGHE; r++)
        for (int c = 0; c < COLONNE; c++)
            g[r][c] = VUOTA;
}

int gioco_cadi(Griglia g, int colonna, char pedina) {
    if (colonna < 0 || colonna >= COLONNE) return COLONNA_NON_VALIDA;

    /* Si parte dal basso (riga RIGHE-1) e si sale: la prima casella vuota è dove cade */
    for (int r = RIGHE - 1; r >= 0; r--) {
        if (g[r][colonna] == VUOTA) {
            g[r][colonna] = pedina;
            return r;
        }
    }
    return COLONNA_PIENA;   // nessuna casella vuota in questa colonna
}

/* Conta le pedine uguali a quella in (riga, colonna) andando in una direzione
   (passo_r, passo_c), senza contare la casella di partenza.
   Esempio: passo (0, 1) = verso destra; (1, 1) = in basso a destra. */
static int conta_in_direzione(const Griglia g, int riga, int colonna, int passo_r, int passo_c) {
    char pedina = g[riga][colonna];
    int quante = 0;
    int r = riga + passo_r, c = colonna + passo_c;
    while (r >= 0 && r < RIGHE && c >= 0 && c < COLONNE && g[r][c] == pedina) {
        quante++;
        r += passo_r;
        c += passo_c;
    }
    return quante;
}

bool gioco_vittoria(const Griglia g, int riga, int colonna) {
    if (g[riga][colonna] == VUOTA) return false;

    /* Le 4 direzioni da controllare. Per ognuna conto da entrambi i lati:
       es. orizzontale = pedine a sinistra + pedine a destra + quella appena messa. */
    const int direzioni[4][2] = {
        {0, 1},    // orizzontale
        {1, 0},    // verticale
        {1, 1},    // diagonale "\"
        {1, -1},   // diagonale "/"
    };
    for (int d = 0; d < 4; d++) {
        int pr = direzioni[d][0], pc = direzioni[d][1];
        int in_fila = 1
                    + conta_in_direzione(g, riga, colonna,  pr,  pc)
                    + conta_in_direzione(g, riga, colonna, -pr, -pc);
        if (in_fila >= 4) return true;
    }
    return false;
}

bool gioco_fila_vincente(const Griglia g, int riga, int colonna, int fila[4][2]) {
    if (g[riga][colonna] == VUOTA) return false;
    const int direzioni[4][2] = { {0, 1}, {1, 0}, {1, 1}, {1, -1} };   // come in gioco_vittoria

    for (int d = 0; d < 4; d++) {
        int pr = direzioni[d][0], pc = direzioni[d][1];
        int indietro = conta_in_direzione(g, riga, colonna, -pr, -pc);
        int avanti   = conta_in_direzione(g, riga, colonna,  pr,  pc);
        int lunghezza = indietro + 1 + avanti;
        if (lunghezza < 4) continue;

        /* La fila va dalla casella "indietro" a quella "avanti". La pedina appena
           messa è in posizione "indietro" (contando da 0). Si scelgono 4 caselle
           consecutive che la contengono: si parte al massimo 3 posti prima di lei,
           senza uscire dalla fila. */
        int inizio = indietro - 3;
        if (inizio < 0) inizio = 0;
        if (inizio > lunghezza - 4) inizio = lunghezza - 4;

        int r0 = riga - indietro * pr, c0 = colonna - indietro * pc;   // prima casella della fila
        for (int k = 0; k < 4; k++) {
            fila[k][0] = r0 + (inizio + k) * pr;
            fila[k][1] = c0 + (inizio + k) * pc;
        }
        return true;
    }
    return false;
}

bool gioco_griglia_piena(const Griglia g) {
    /* Basta guardare la riga in alto: se una colonna ha spazio, la sua cima è vuota */
    for (int c = 0; c < COLONNE; c++)
        if (g[0][c] == VUOTA) return false;
    return true;
}

void gioco_in_testo(const Griglia g, char *testo) {
    int k = 0;
    for (int r = 0; r < RIGHE; r++)
        for (int c = 0; c < COLONNE; c++)
            testo[k++] = g[r][c];
    testo[k] = '\0';
}
