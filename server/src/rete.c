/*
 * rete.c - Invio dei messaggi e lettura una riga alla volta dal socket.
 */
#include <errno.h>       // errno, EINTR
#include <string.h>      // strlen, memchr, memcpy, memmove
#include <sys/socket.h>  // send, recv

#include "rete.h"

/* Invia una stringa completa sul socket.
   send() può spedire solo una parte dei byte: si ripete finché non è partito tutto. */
int invia_tutto(int fd, const char *msg) {
    size_t totale = strlen(msg), inviati = 0;
    while (inviati < totale) {
        ssize_t n = send(fd, msg + inviati, totale - inviati, 0);
        if (n <= 0) return -1;          // errore, connessione chiusa o timeout
        inviati += (size_t)n;
    }
    return 0;
}

void lettore_init(LettoreRighe *l, int fd) {
    l->fd = fd;
    l->usati = 0;
    l->scartando = false;
}

int leggi_riga(LettoreRighe *l, char *riga) {
    while (true) {
        /* 1. C'è già una riga completa tra i byte accumulati? Si cerca il '\n'. */
        char *a_capo = memchr(l->dati, '\n', l->usati);
        if (a_capo != NULL) {
            size_t lung = (size_t)(a_capo - l->dati);   // caratteri prima del '\n'
            bool era_troppo_lunga = l->scartando;

            if (!era_troppo_lunga) {
                memcpy(riga, l->dati, lung);             // si copia la riga...
                riga[lung] = '\0';                       // ...e la si chiude come stringa C
                if (lung > 0 && riga[lung - 1] == '\r') // alcuni client (es. Windows) mandano "\r\n"
                    riga[lung - 1] = '\0';
            }

            /* La riga (e il '\n') viene tolta dall'inizio: i byte rimasti tornano in testa */
            size_t consumati = lung + 1;
            memmove(l->dati, l->dati + consumati, l->usati - consumati);
            l->usati -= consumati;
            l->scartando = false;

            return era_troppo_lunga ? RIGA_TROPPO_LUNGA : RIGA_OK;
        }

        /* 2. Nessun '\n' e buffer pieno: la riga è troppo lunga.
              Quanto ricevuto finora viene buttato e si continua a scartare
              fino al prossimo '\n'. */
        if (l->usati == sizeof(l->dati)) {
            l->usati = 0;
            l->scartando = true;
        }

        /* 3. Servono altri byte: si aspettano da recv() */
        ssize_t n = recv(l->fd, l->dati + l->usati, sizeof(l->dati) - l->usati, 0);
        if (n == 0) return RIGA_CHIUSA;           // il client ha chiuso
        if (n < 0) {
            if (errno == EINTR) continue;         // interrotta da un segnale: si riprova
            return RIGA_ERRORE;
        }
        l->usati += (size_t)n;
    }
}
