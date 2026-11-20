/*
 * Server Forza 4 - versione minima.
 * Accetta connessioni TCP sulla porta 5000 e gestisce ogni client
 * in un thread separato. Per ora risponde "OK" a ogni messaggio ricevuto.
 *
 * File del progetto:
 *   main.c   - avvio del server: socket, bind, listen, accept, un thread per client
 *   stato.c  - dati condivisi (giocatori, partite) e mutex
 *   rete.c   - invio dei messaggi ai client
 */
#include <stdio.h>       // printf, perror
#include <stdlib.h>      // malloc, free, EXIT_SUCCESS
#include <string.h>      // memset, strlen
#include <unistd.h>      // close
#include <signal.h>      // signal, SIGPIPE
#include <pthread.h>     // thread POSIX
#include <arpa/inet.h>   // htons, htonl, inet_ntoa
#include <netinet/in.h>  // struct sockaddr_in
#include <sys/socket.h>  // socket, bind, listen, accept, recv

#include "stato.h"      // giocatori, partite, mutex
#include "rete.h"       // invia_tutto

#define PORTA 5000
#define DIM_BUFFER 1024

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

    char buffer[DIM_BUFFER];
    invia_tutto(fd, "OK benvenuto\n");

    ssize_t letti;
    while ((letti = recv(fd, buffer, sizeof(buffer) - 1, 0)) > 0) {
        buffer[letti] = '\0';           // trasformo i byte ricevuti in una stringa C
        printf("[client %d] %s", fd, buffer);
        fflush(stdout);
        if (invia_tutto(fd, "OK\n") < 0) break;
    }

    /* recv == 0: il client ha chiuso la connessione; recv < 0: errore */
    printf("[client %d] disconnesso\n", fd);
    rimuovi_giocatore(indice);   // libero il posto prima di chiudere il socket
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