package forza4.model;

/**
 * Una richiesta di JOIN arrivata a una delle mie partite:
 * "nome" vuole entrare nella partita "idPartita" (messaggio JOIN_REQUEST).
 */
public record Richiesta(int idPartita, String nome) {
}
