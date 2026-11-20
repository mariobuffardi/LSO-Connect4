/*
 * comandi.c - Riconoscimento ed esecuzione dei comandi ricevuti dai client.
 * Formato di una riga (vedi PROTOCOLLO.md): COMANDO [argomenti separati da spazio]
 */
#include <string.h>   // strchr, strcmp

#include "comandi.h"
#include "rete.h"     // invia_tutto
#include "stato.h"    // giocatori[]

/* QUIT: il server risponde OK; poi il thread chiude la connessione. */
static bool cmd_quit(int fd) {
    invia_tutto(fd, "OK\n");
    return false;   // false = disconnetti il client
}

bool esegui_comando(int indice, char *riga) {
    /* Il fd di questo giocatore è stato scritto da questo stesso thread
       in aggiungi_giocatore(), e cambia solo in rimuovi_giocatore():
       leggerlo qui senza mutex è sicuro. */
    int fd = giocatori[indice].fd;

    /* 1. Divido la riga in comando e argomenti al primo spazio.
          "LOGIN ada" -> comando = "LOGIN", argomenti = "ada"   */
    char *comando = riga;
    char *argomenti = strchr(riga, ' ');   // puntatore al primo spazio (NULL se non c'è)
    if (argomenti != NULL) {
        *argomenti = '\0';                 // al posto dello spazio metto la fine della stringa
        argomenti++;                       // gli argomenti iniziano dopo lo spazio
    } else {
        argomenti = "";                    // nessun argomento
    }
    (void)argomenti;   // per ora nessun comando usa gli argomenti (arriveranno con LOGIN)

    /* 2. Riga vuota (es. Invio premuto per sbaglio): la ignoro */
    if (comando[0] == '\0') return true;

    /* 3. Scelgo cosa fare in base al comando */
    if (strcmp(comando, "QUIT") == 0) return cmd_quit(fd);

    /* Comando sconosciuto (LOGIN, CREATE, ... arriveranno nei prossimi passi) */
    invia_tutto(fd, "ERR UNKNOWN_COMMAND\n");
    return true;
}
