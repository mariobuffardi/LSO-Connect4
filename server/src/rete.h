/*
 * rete.h - Funzioni per inviare messaggi ai client.
 */
#ifndef RETE_H
#define RETE_H

/* Invia una stringa completa sul socket fd.
   Restituisce 0 se tutto è stato inviato, -1 se la connessione è caduta. */
int invia_tutto(int fd, const char *msg);

#endif
