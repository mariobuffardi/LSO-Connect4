package forza4.gui.views;

import forza4.model.PartitaInfo;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Lobby: solo grafica. Mostra l'elenco delle partite (che riceve già pronto
 * dal modello) e i pulsanti. Quando si preme un pulsante avvisa il
 * LobbyController; non sa niente del server né del protocollo.
 */
public class LobbyView {

    private final StackPane radice;
    private final Label messaggio = new Label();

    /**
     * @param mioNome        nome del giocatore, per l'intestazione e per "creata da te"
     * @param partite        l'elenco del modello: quando cambia, la lista si ridisegna da sola
     * @param allaCreazione  cosa fare quando si preme "Crea partita"
     * @param allAggiornamento cosa fare quando si preme "Aggiorna"
     */
    public LobbyView(String mioNome, ObservableList<PartitaInfo> partite,
                     Runnable allaCreazione, Runnable allAggiornamento) {
        // --- Intestazione ---
        Label titolo = new Label("Partite");
        titolo.getStyleClass().add("titolo-lobby");
        Label giocatore = new Label("Giocatore: " + mioNome);
        giocatore.getStyleClass().add("sottotitolo");

        // --- Elenco delle partite ---
        ListView<PartitaInfo> lista = new ListView<>(partite);
        lista.getStyleClass().add("lista-partite");
        lista.setPlaceholder(new Label("Nessuna partita disponibile: creane una!"));
        lista.setPrefHeight(300);
        lista.setCellFactory(v -> new CellaPartita(mioNome));   // come disegnare ogni riga

        // --- Pulsanti e barra dei messaggi ---
        Button pulsanteCrea = new Button("Crea partita");
        pulsanteCrea.getStyleClass().add("primario");
        pulsanteCrea.setOnAction(e -> allaCreazione.run());

        Button pulsanteAggiorna = new Button("Aggiorna");
        pulsanteAggiorna.getStyleClass().add("secondario");
        pulsanteAggiorna.setOnAction(e -> allAggiornamento.run());

        HBox pulsanti = new HBox(10, pulsanteAggiorna, pulsanteCrea);
        pulsanti.setAlignment(Pos.CENTER_RIGHT);

        messaggio.getStyleClass().add("info");

        // --- Composizione della schermata ---
        VBox intestazione = new VBox(2, titolo, giocatore);
        VBox scheda = new VBox(16, intestazione, lista, pulsanti, messaggio);
        scheda.getStyleClass().add("scheda");
        scheda.setMaxWidth(600);
        scheda.setMaxHeight(VBox.USE_PREF_SIZE);

        radice = new StackPane(scheda);
        radice.getStyleClass().add("sfondo");
    }

    public Parent getRadice() {
        return radice;
    }

    /** Messaggio informativo (es. "Hai creato la partita #3"). */
    public void mostraInfo(String testo) {
        messaggio.getStyleClass().setAll("label", "info");
        messaggio.setText(testo);
    }

    /** Messaggio di errore, in rosso. */
    public void mostraErrore(String testo) {
        messaggio.getStyleClass().setAll("label", "errore");
        messaggio.setText(testo);
    }

    /** Lo stato scritto per l'utente. */
    private static String statoLeggibile(String stato) {
        switch (stato) {
            case "IN_ATTESA": return "In attesa";
            case "IN_CORSO":  return "In corso";
            case "TERMINATA": return "Terminata";
            default:          return stato;
        }
    }

    /** Il nome della classe CSS che colora l'etichetta dello stato. */
    private static String classeStato(String stato) {
        switch (stato) {
            case "IN_ATTESA": return "stato-in-attesa";
            case "IN_CORSO":  return "stato-in-corso";
            default:          return "stato-terminata";
        }
    }

    /** Come si disegna una riga dell'elenco: #ID, creatore ed etichetta colorata dello stato. */
    private static class CellaPartita extends ListCell<PartitaInfo> {
        private final String mioNome;

        CellaPartita(String mioNome) {
            this.mioNome = mioNome;
        }

        @Override
        protected void updateItem(PartitaInfo partita, boolean vuota) {
            super.updateItem(partita, vuota);
            if (vuota || partita == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            Label id = new Label("#" + partita.id());
            id.getStyleClass().add("id-partita");

            String autore = partita.creatore().equals(mioNome) ? "creata da te" : "creata da " + partita.creatore();
            Label creatore = new Label(autore);
            creatore.getStyleClass().add("creatore-partita");

            Region spazio = new Region();               // spinge l'etichetta dello stato a destra
            HBox.setHgrow(spazio, Priority.ALWAYS);

            Label stato = new Label(statoLeggibile(partita.stato()));
            stato.getStyleClass().addAll("etichetta-stato", classeStato(partita.stato()));

            HBox riga = new HBox(12, id, creatore, spazio, stato);
            riga.setAlignment(Pos.CENTER_LEFT);
            riga.getStyleClass().add("riga-partita");

            setText(null);
            setGraphic(riga);
        }
    }
}
