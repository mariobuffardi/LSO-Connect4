/*
 * stato.c - Definizione dei dati condivisi e delle funzioni che li modificano.
 */
#include "stato.h"

/* Stato condiviso tra tutti i thread.
   Gli array globali partono azzerati: tutti i posti sono liberi (false). */
Giocatore giocatori[MAX_GIOCATORI];
Partita   partite[MAX_PARTITE];
int       prossimo_id_partita = 1;   // gli ID non vengono mai riutilizzati

/* Un solo mutex protegge giocatori[], partite[] e prossimo_id_partita.
   Regola: si prende prima di leggere o scrivere questi dati, si rilascia subito dopo,
   e non lo si tiene mai mentre si aspetta la rete (recv). */
pthread_mutex_t mutex_stato = PTHREAD_MUTEX_INITIALIZER;

/* Registra un nuovo client in un posto libero.
   Restituisce l'indice in giocatori[], oppure NESSUNO se il server è pieno. */
int aggiungi_giocatore(int fd) {
    int indice = NESSUNO;
    pthread_mutex_lock(&mutex_stato);
    for (int i = 0; i < MAX_GIOCATORI; i++) {
        if (!giocatori[i].occupato) {
            giocatori[i].occupato = true;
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
void rimuovi_giocatore(int indice) {
    pthread_mutex_lock(&mutex_stato);
    giocatori[indice].occupato = false;
    giocatori[indice].fd = -1;
    giocatori[indice].nome[0] = '\0';
    giocatori[indice].partita_id = 0;
    pthread_mutex_unlock(&mutex_stato);
}
