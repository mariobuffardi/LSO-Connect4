/*
 * Server Forza 4 - versione minima.
 * Accetta connessioni TCP sulla porta 5000 e gestisce ogni client
 * in un thread separato. Per ora risponde "OK" a ogni messaggio ricevuto.
 *
 * Nucleo, passo 1: strutture dati condivise (giocatori e partite) protette
 * da un mutex. Ogni client connesso occupa un posto nell'array giocatori[].
 */
#include <stdio.h>       // printf, perror
#include <stdlib.h>      // malloc, free, EXIT_SUCCESS
#include <string.h>      // memset, strlen
#include <unistd.h>      // close
#include <signal.h>      // signal, SIGPIPE
#include <pthread.h>     // thread POSIX
#include <arpa/inet.h>   // htons, htonl, inet_ntoa
#include <netinet/in.h>  // struct sockaddr_in
#include <sys/socket.h>  // socket, bind, listen, accept, send, recv

#define PORTA 5000
#define DIM_BUFFER 1024

/* ------------------------------------------------------------------ */
/*  Strutture dati condivise                                           */
/* ------------------------------------------------------------------ */

#define MAX_GIOCATORI 64   // client collegati contemporaneamente
#define MAX_PARTITE   64   // partite esistenti contemporaneamente
#define MAX_RICHIESTE 20   // richieste di JOIN per partita (vedi PROTOCOLLO.md)
#define LUNG_NOME     16   // lunghezza massima del nome (vedi PROTOCOLLO.md)
#define RIGHE         6
#define COLONNE       7
#define NESSUNO      (-1)  // indice "vuoto" negli array

/* Stati di una partita, come in PROTOCOLLO.md */
typedef enum { CREATA, IN_ATTESA, IN_CORSO, TERMINATA } StatoPartita;

/* Un client collegato. Il posto è libero quando occupato == 0. */
typedef struct {
    int  occupato;               // 1 se questo posto dell'array è in uso
    int  fd;                     // socket del client
    char nome[LUNG_NOME + 1];    // nome scelto con LOGIN ("" finché non lo fa); +1 per '\0'
    int  partita_id;             // ID della partita in corso (0 = nessuna)
} Giocatore;

/* Una partita. Il posto è libero quando occupata == 0. */
typedef struct {
    int  occupata;               // 1 se questo posto dell'array è in uso
    int  id;                     // identificativo univoco (1, 2, 3, ...)
    StatoPartita stato;
    int  creatore;               // indice in giocatori[] del creatore
    int  avversario;             // indice in giocatori[] dell'avversario (NESSUNO se manca)
    int  turno;                  // indice in giocatori[] di chi deve muovere
    char griglia[RIGHE][COLONNE];          // '.' vuota, 'R' / 'G' pedine
    int  richieste[MAX_RICHIESTE];         // indici in giocatori[] di chi ha chiesto JOIN
    int  n_richieste;                      // quante richieste ci sono nella lista
} Partita;

/* Stato condiviso tra tutti i thread.
   Gli array globali partono azzerati: tutti i posti sono liberi. */
Giocatore giocatori[MAX_GIOCATORI];
Partita   partite[MAX_PARTITE];
int       prossimo_id_partita = 1;   // gli ID non vengono mai riutilizzati

/* Un solo mutex protegge giocatori[], partite[] e prossimo_id_partita.
   Regola: si prende prima di leggere o scrivere questi dati, si rilascia subito dopo,
   e non lo si tiene mai mentre si aspetta la rete (recv). */
pthread_mutex_t mutex_stato = PTHREAD_MUTEX_INITIALIZER;

/* Registra un nuovo client in un posto libero.
   Restituisce l'indice in giocatori[], oppure NESSUNO se il server è pieno. */
static int aggiungi_giocatore(int fd) {
    int indice = NESSUNO;
    pthread_mutex_lock(&mutex_stato);
    for (int i = 0; i < MAX_GIOCATORI; i++) {
        if (!giocatori[i].occupato) {
            giocatori[i].occupato = 1;
            giocatori[i].fd = fd;
            giocatori[i].nome[0] = '\0';     // non ha ancora fatto LOGIN
            giocatori[i].partita_id = 0;
            indice = i;
            break;
        }
    }
    pthread_mutex_unlock(&mutex_stato);
    return indice;
}

/* Libera il posto di un client che si è disconnesso. */
static void rimuovi_giocatore(int indice) {
    pthread_mutex_lock(&mutex_stato);
    giocatori[indice].occupato = 0;
    giocatori[indice].fd = -1;
    giocatori[indice].nome[0] = '\0';
    giocatori[indice].partita_id = 0;
    pthread_mutex_unlock(&mutex_stato);
}

/* Invia una stringa completa sul socket.
   send() potrebbe spedire solo una parte dei byte: ripetiamo finché non è tutto inviato. */
static int invia_tutto(int fd, const char *msg) {
    size_t totale = strlen(msg), inviati = 0;
    while (inviati < totale) {
        ssize_t n = send(fd, msg + inviati, totale - inviati, 0);
        if (n <= 0) return -1;          // errore o connessione chiusa
        inviati += (size_t)n;
    }
    return 0;
}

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