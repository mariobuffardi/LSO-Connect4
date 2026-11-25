package forza4.model;

import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * I dati della lobby: l'elenco delle partite e le richieste di JOIN
 * arrivate alle mie partite.
 *
 * È una copia locale di quello che ha detto il server: le regole
 * (chi può entrare, quando una partita è in corso, ...) restano nel server.
 *
 * Gli elenchi sono ObservableList: quando cambiano, la LobbyView si
 * ridisegna da sola. Vanno modificati solo dal thread di JavaFX.
 */
public class ModelloLobby {

    private final ObservableList<PartitaInfo> partite = FXCollections.observableArrayList();
    private final ObservableList<Richiesta> richieste = FXCollections.observableArrayList();

    /** L'elenco delle partite da mostrare (la view lo osserva). */
    public ObservableList<PartitaInfo> getPartite() {
        return partite;
    }

    /** Le richieste di JOIN per le mie partite (la view le osserva). */
    public ObservableList<Richiesta> getRichieste() {
        return richieste;
    }

    /** Sostituisce tutto l'elenco (risposta a LIST). */
    public void sostituisciTutte(List<PartitaInfo> nuove) {
        partite.setAll(nuove);
    }

    /** Aggiunge una partita; se c'era già una partita con lo stesso ID, la sostituisce. */
    public void aggiungi(PartitaInfo partita) {
        rimuovi(partita.id());
        partite.add(partita);
    }

    /** Toglie una partita, e con lei le richieste che la riguardano. */
    public void rimuovi(int id) {
        partite.removeIf(p -> p.id() == id);
        richieste.removeIf(r -> r.idPartita() == id);
    }

    /** Cambia lo stato di una partita (es. da IN_ATTESA a IN_CORSO). */
    public void cambiaStato(int id, String stato) {
        for (int k = 0; k < partite.size(); k++) {
            PartitaInfo p = partite.get(k);
            if (p.id() == id) {
                partite.set(k, new PartitaInfo(id, p.creatore(), stato));   // i record non si modificano: si sostituiscono
            }
        }
        if (!stato.equals("IN_ATTESA")) {
            richieste.removeIf(r -> r.idPartita() == id);   // la partita non accetta più richieste
        }
    }

    /** Cerca una partita per ID (null se non c'è). */
    public PartitaInfo trova(int id) {
        for (PartitaInfo p : partite) {
            if (p.id() == id) {
                return p;
            }
        }
        return null;
    }

    public void aggiungiRichiesta(Richiesta richiesta) {
        rimuoviRichiesta(richiesta.idPartita(), richiesta.nome());
        richieste.add(richiesta);
    }

    public void rimuoviRichiesta(int idPartita, String nome) {
        richieste.removeIf(r -> r.idPartita() == idPartita && r.nome().equals(nome));
    }
}
