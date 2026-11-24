/*
 * Server Forza 4.
 * Accetta connessioni TCP sulla porta 5000 e gestisce ogni client
 * in un thread separato, che legge una riga alla volta e la passa a esegui_comando.
 *
 * File del progetto:
 *   main.c   - avvio del server: socket, bind, listen, accept, un thread per client
 *   stato.c  - dati condivisi (giocatori, partite) e mutex
 *   rete.c   - invio dei messaggi e lettura una riga alla volta
 *   comandi.c - riconosce ed esegue i comandi ricevuti dai client
 */
#include <stdio.h>       // printf, perror
#include <stdlib.h>      // malloc, free, EXIT_SUCCESS
#include <string.h>      // memset, strlen
#include <unistd.h>      // close
#include <signal.h>      // signal, SIGPIPE
#include <pthread.h>     // thread POSIX
#include <arpa/inet.h>   // htons, htonl, inet_ntoa
#include <netinet/in.h>  // struct sockaddr_in
#include <sys/socket.h>  // socket, bind, listen, accept, recv, setsockopt
#include <sys/time.h>    // struct timeval

#include "stato.h"      // giocatori, partite, mutex
#include "rete.h"       // leggi_riga
#include "comandi.h"    // esegui_comando

#define PORTA 5000

/* Tempo massimo per inviare un messaggio a un client (in secondi).
   Gli invii avvengono con mutex_stato preso: senza un limite, un client che
   non legge (programma bloccato, rete lenta) fermerebbe tutto il server.
   Un client sano riceve in pochi millisecondi, quindi 2 secondi bastano. */
#define TIMEOUT_INVIO_SEC 2

/* Funzione eseguita dal thread dedicato a un singolo client. */
static void *gestisci_client(void *arg) {
    int fd = *(int *)arg;               // recupero il numero della "linea" del client
    free(arg);                          // la memoria allocata nel main non serve più

    /* Registro il client nell'array condiviso */
    int indice = aggiungi_giocatore(fd);
    if (indice == NESSUNO) {
        printf("[client %d] server pieno, connessione rifiutata\n", fd);
        fflush(stdout);
        close(fd);
        return NULL;
    }

    /* Tutti gli invii avvengono con il mutex preso (vedi stato.c) */
    pthread_mutex_lock(&mutex_stato);
    invia_a_giocatore(indice, "OK benvenuto\n");
    pthread_mutex_unlock(&mutex_stato);

    LettoreRighe lettore;
    lettore_init(&lettore, fd);
    char riga[MAX_RIGA + 1];

    /* Ciclo del client: leggo una riga alla volta e la eseguo,
       finché il client chiude, c'è un errore o arriva QUIT. */
    bool continua = true;
    while (continua) {
        int esito = leggi_riga(&lettore, riga);
        if (esito == RIGA_OK) {
            printf("[client %d] %s\n", fd, riga);
            fflush(stdout);
            continua = esegui_comando(indice, riga);   // false dopo QUIT
        } else if (esito == RIGA_TROPPO_LUNGA) {
            pthread_mutex_lock(&mutex_stato);
            invia_a_giocatore(indice, "ERR BAD_ARGS riga troppo lunga\n");
            pthread_mutex_unlock(&mutex_stato);
        } else {
            continua = false;   // RIGA_CHIUSA o RIGA_ERRORE
        }
    }

    /* Il client ha chiuso, c'è stato un errore, oppure ha scritto QUIT */
    printf("[client %d] disconnesso\n", fd);
    fflush(stdout);              // senza fflush, in Docker o su file la riga resterebbe nel buffer
    rimuovi_giocatore(indice);   // libero il posto e sistemo le sue partite, poi chiudo il socket:
                                 // così nessun altro thread può più scrivere su questo fd
    close(fd);
    return NULL;
}

int main(void) {
    /* Se un client si disconnette mentre gli scriviamo, il sistema invierebbe
       il segnale SIGPIPE, che di default termina il programma: lo ignoriamo. */
    signal(SIGPIPE, SIG_IGN);

    /* 1. socket(): creo il punto di comunicazione (IPv4, TCP) */
    int server_fd = socket(AF_INET, SOCK_STREAM, 0);
    if (server_fd < 0) { perror("socket"); return EXIT_FAILURE; }

    /* Permette di riavviare subito il server sulla stessa porta */
    int opt = 1;
    setsockopt(server_fd, SOL_SOCKET, SO_REUSEADDR, &opt, sizeof(opt));

    /* 2. bind(): associo il socket all'indirizzo e alla porta */
    struct sockaddr_in indirizzo;
    memset(&indirizzo, 0, sizeof(indirizzo));
    indirizzo.sin_family = AF_INET;                  // IPv4
    indirizzo.sin_addr.s_addr = htonl(INADDR_ANY);   // accetto connessioni su qualsiasi interfaccia
    indirizzo.sin_port = htons(PORTA);               // porta 5000

    if (bind(server_fd, (struct sockaddr *)&indirizzo, sizeof(indirizzo)) < 0) {
        perror("bind"); return EXIT_FAILURE;
    }

    /* 3. listen(): il socket inizia ad accettare richieste (coda max 16) */
    if (listen(server_fd, 16) < 0) { perror("listen"); return EXIT_FAILURE; }

    printf("Server in ascolto sulla porta %d\n", PORTA);
    fflush(stdout);

    /* 4. Ciclo infinito: aspetto i client uno alla volta */
    while (1) {
        struct sockaddr_in client;
        socklen_t len = sizeof(client);
        int client_fd = accept(server_fd, (struct sockaddr *)&client, &len);
        if (client_fd < 0) { perror("accept"); continue; }

        printf("Nuova connessione da %s (fd %d)\n", inet_ntoa(client.sin_addr), client_fd);
        fflush(stdout);

        /* Passo il descrittore al thread tramite memoria dinamica:
           ogni thread riceve la sua copia, senza condividere variabili del ciclo. */
        /* Se un invio a questo client non riesce entro TIMEOUT_INVIO_SEC,
           send() si arrende e restituisce un errore invece di aspettare per sempre. */
        struct timeval limite = { .tv_sec = TIMEOUT_INVIO_SEC, .tv_usec = 0 };
        setsockopt(client_fd, SOL_SOCKET, SO_SNDTIMEO, &limite, sizeof(limite));

        int *arg = malloc(sizeof(int));
        if (!arg) { close(client_fd); continue; }
        *arg = client_fd;

        /* 5. Creo un thread dedicato al client */
        pthread_t tid;
        if (pthread_create(&tid, NULL, gestisci_client, arg) != 0) {
            perror("pthread_create");
            close(client_fd);
            free(arg);
            continue;
        }
        pthread_detach(tid);   // le risorse del thread si liberano da sole quando termina
    }

    close(server_fd);
    return EXIT_SUCCESS;
}