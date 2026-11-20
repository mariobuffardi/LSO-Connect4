/*
 * rete.c - Invio dei messaggi ai client.
 */
#include <string.h>      // strlen
#include <sys/socket.h>  // send

#include "rete.h"

/* Invia una stringa completa sul socket.
   send() potrebbe spedire solo una parte dei byte: ripetiamo finché non è tutto inviato. */
int invia_tutto(int fd, const char *msg) {
    size_t totale = strlen(msg), inviati = 0;
    while (inviati < totale) {
        ssize_t n = send(fd, msg + inviati, totale - inviati, 0);
        if (n <= 0) return -1;          // errore o connessione chiusa
        inviati += (size_t)n;
    }
    return 0;
}
