package forza4.model;

/**
 * Una partita come la vede il client nella lobby: ID, creatore e stato
 * (gli stessi tre dati della risposta GAMES id:creatore:stato).
 * "record" crea da solo costruttore, campi e metodi id(), creatore(), stato().
 * Lo stato è scritto come nel protocollo: "IN_ATTESA", "IN_CORSO", "TERMINATA".
 */
public record PartitaInfo(int id, String creatore, String stato) {
}
