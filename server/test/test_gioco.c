/*
 * test_gioco.c - Prove delle regole di Forza 4 (gioco.c), senza server.
 * Uso: dalla cartella server, "make test".
 */
#include <stdio.h>
#include <string.h>

#include "../src/gioco.h"

static int errori = 0;

/* Controlla una condizione e stampa l'esito */
static void verifica(int condizione, const char *descrizione) {
    printf("%s  %s\n", condizione ? "[OK]  " : "[ERRORE]", descrizione);
    if (!condizione) errori++;
}

/* Mette una serie di pedine: colonne[i] riceve la pedina pedine[i].
   Restituisce la riga dell'ultima pedina messa. */
static int metti(Griglia g, const char *pedine, const int *colonne, int quante) {
    int riga = -1;
    for (int i = 0; i < quante; i++) riga = gioco_cadi(g, colonne[i], pedine[i]);
    return riga;
}

int main(void) {
    Griglia g;

    /* --- Caduta della pedina --- */
    gioco_svuota(g);
    verifica(gioco_cadi(g, 3, 'R') == RIGHE - 1, "la prima pedina cade sul fondo");
    verifica(gioco_cadi(g, 3, 'G') == RIGHE - 2, "la seconda si appoggia sopra la prima");
    verifica(gioco_cadi(g, 7, 'R') == COLONNA_NON_VALIDA, "colonna 7 non valida");
    verifica(gioco_cadi(g, -1, 'R') == COLONNA_NON_VALIDA, "colonna -1 non valida");
    gioco_svuota(g);
    for (int i = 0; i < RIGHE; i++) gioco_cadi(g, 0, 'R');
    verifica(gioco_cadi(g, 0, 'G') == COLONNA_PIENA, "colonna piena dopo 6 pedine");

    /* --- Vittorie nelle 4 direzioni --- */
    {   // orizzontale: R in colonne 0,1,2,3 sul fondo
        gioco_svuota(g);
        int c[] = {0, 1, 2, 3};
        int r = metti(g, "RRRR", c, 4);
        verifica(gioco_vittoria(g, r, 3), "vittoria orizzontale");
    }
    {   // verticale: 4 R nella colonna 5
        gioco_svuota(g);
        int c[] = {5, 5, 5, 5};
        int r = metti(g, "RRRR", c, 4);
        verifica(gioco_vittoria(g, r, 5), "vittoria verticale");
    }
    {   // diagonale "/" : R sale da (fondo, col 0) a (fondo-3, col 3)
        gioco_svuota(g);
        int c[] = {1, 2, 2, 3, 3, 3, 0, 1, 2, 3};
        int r = metti(g, "GGGGGGRRRR", c, 10);
        verifica(gioco_vittoria(g, r, 3), "vittoria diagonale /");
    }
    {   // diagonale "\" : R scende da (fondo-3, col 0) a (fondo, col 3)
        gioco_svuota(g);
        int c[] = {0, 0, 0, 1, 1, 2, 3, 2, 1, 0};
        int r = metti(g, "GGGGGGRRRR", c, 10);
        verifica(gioco_vittoria(g, r, 0), "vittoria diagonale \\");
    }
    {   // tre in fila non bastano
        gioco_svuota(g);
        int c[] = {0, 1, 2};
        int r = metti(g, "RRR", c, 3);
        verifica(!gioco_vittoria(g, r, 2), "tre in fila: nessuna vittoria");
    }
    {   // quattro in fila ma di colori diversi
        gioco_svuota(g);
        int c[] = {0, 1, 2, 3};
        int r = metti(g, "RRGR", c, 4);
        verifica(!gioco_vittoria(g, r, 3), "R R G R: nessuna vittoria");
    }

    /* --- Le 4 pedine della fila vincente --- */
    {   // orizzontale sul fondo, ultima pedina in colonna 3
        gioco_svuota(g);
        int c[] = {0, 1, 2, 3};
        int r = metti(g, "RRRR", c, 4);
        int f[4][2];
        int ok = gioco_fila_vincente(g, r, 3, f);
        verifica(ok && f[0][0] == RIGHE - 1 && f[0][1] == 0 && f[3][1] == 3,
                 "fila vincente orizzontale: colonne 0-3 sul fondo");
    }
    {   // cinque in fila (colonne 0-4), ultima pedina in mezzo (colonna 2):
        // la fila scelta deve contenere la colonna 2
        gioco_svuota(g);
        int c[] = {0, 1, 3, 4, 2};
        int r = metti(g, "RRRRR", c, 5);
        int f[4][2];
        int ok = gioco_fila_vincente(g, r, 2, f);
        int contiene = 0;
        for (int k = 0; k < 4; k++) if (f[k][1] == 2) contiene = 1;
        verifica(ok && contiene && f[3][1] - f[0][1] == 3, "fila di 5: 4 caselle che contengono l'ultima mossa");
    }
    {   // diagonale "/" dell'esempio precedente
        gioco_svuota(g);
        int c[] = {1, 2, 2, 3, 3, 3, 0, 1, 2, 3};
        int r = metti(g, "GGGGGGRRRR", c, 10);
        int f[4][2];
        int ok = gioco_fila_vincente(g, r, 3, f);
        int tutte_r = 1;
        for (int k = 0; k < 4; k++) if (g[f[k][0]][f[k][1]] != 'R') tutte_r = 0;
        verifica(ok && tutte_r, "fila vincente diagonale: 4 pedine R");
    }
    {   // nessuna vittoria
        gioco_svuota(g);
        int c[] = {0, 1, 2};
        int r = metti(g, "RRR", c, 3);
        int f[4][2];
        verifica(!gioco_fila_vincente(g, r, 2, f), "tre in fila: nessuna fila vincente");
    }

    /* --- Pareggio: griglia piena senza quattro in fila --- */
    {
        const char *righe[RIGHE] = {   // dall'alto
            "RRGGRRG", "RRGGRRG", "GGRRGGR", "RRGGRRG", "GGRRGGR", "GGRRGGR"
        };
        for (int r = 0; r < RIGHE; r++) memcpy(g[r], righe[r], COLONNE);
        int qualcuno_vince = 0;
        for (int r = 0; r < RIGHE; r++)
            for (int c = 0; c < COLONNE; c++)
                if (gioco_vittoria(g, r, c)) qualcuno_vince = 1;
        verifica(gioco_griglia_piena(g) && !qualcuno_vince, "griglia piena senza vincitori: pareggio");
        gioco_svuota(g);
        verifica(!gioco_griglia_piena(g), "griglia vuota non è piena");
    }

    /* --- Testo per BOARD --- */
    {
        gioco_svuota(g);
        gioco_cadi(g, 0, 'R');
        char testo[RIGHE * COLONNE + 1];
        gioco_in_testo(g, testo);
        verifica(strlen(testo) == 42 && testo[35] == 'R' && testo[0] == VUOTA,
                 "BOARD: 42 caratteri, la pedina sul fondo è il 36° carattere");
    }

    printf("\n%s (%d errori)\n", errori == 0 ? "Tutte le prove superate" : "CI SONO ERRORI", errori);
    return errori == 0 ? 0 : 1;
}
