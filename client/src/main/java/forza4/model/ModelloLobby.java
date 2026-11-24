package forza4.model;

import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * I dati della lobby: l'elenco delle partite.
 *
 * È una copia locale di quello che ha detto il server: le regole
 * (chi può entrare, quando una partita è in corso, ...) restano nel server.
 *
 * L'elenco è una ObservableList: quando cambia, la ListView della
 * LobbyView si ridisegna da sola. Va modificato solo dal thread di JavaFX.
 */
public class ModelloLobby {

    private final ObservableList<PartitaInfo> partite = FXCollections.observableArrayList();

    /** L'elenco da mostrare (la view lo osserva). */
    public ObservableList<PartitaInfo> getPartite() {
        return partite;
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

    public void rimuovi(int id) {
        partite.removeIf(p -> p.id() == id);
    }

    /** Cambia lo stato di una partita (es. da IN_ATTESA a IN_CORSO). */
    public void cambiaStato(int id, String stato) {
        for (int k = 0; k < partite.size(); k++) {
            PartitaInfo p = partite.get(k);
            if (p.id() == id) {
                partite.set(k, new PartitaInfo(id, p.creatore(), stato));   // i record non si modificano: si sostituiscono
            }
        }
    }
}
