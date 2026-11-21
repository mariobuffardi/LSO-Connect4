package forza4.gui;

/**
 * Una partita come la vede il client nella lobby: ID, creatore e stato
 * (gli stessi tre dati della risposta GAMES id:creatore:stato).
 * "record" crea da solo costruttore, campi e metodi id(), creatore(), stato().
 */
public record PartitaInfo(int id, String creatore, String stato) {

    /** Lo stato scritto per l'utente. */
    public String statoLeggibile() {
        switch (stato) {
            case "IN_ATTESA": return "In attesa";
            case "IN_CORSO":  return "In corso";
            case "TERMINATA": return "Terminata";
            default:          return stato;
        }
    }

    /** Il nome della classe CSS che colora l'etichetta dello stato. */
    public String classeStato() {
        switch (stato) {
            case "IN_ATTESA": return "stato-in-attesa";
            case "IN_CORSO":  return "stato-in-corso";
            default:          return "stato-terminata";
        }
    }
}
