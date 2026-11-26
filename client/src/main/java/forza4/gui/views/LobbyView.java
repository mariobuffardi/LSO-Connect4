package forza4.gui.views;

import forza4.model.PartitaInfo;
import forza4.model.Richiesta;
import java.util.function.Consumer;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.collections.ListChangeListener;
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
 * Lobby: solo grafica. Mostra l'elenco delle partite e le richieste di JOIN
 * (che riceve già pronti dal modello) e i pulsanti. Quando si preme un pulsante
 * avvisa il LobbyController; non sa niente del server né del protocollo.
 */
public class LobbyView {

    private final StackPane radice;
    private final Label messaggio = new Label();

    /**
     * @param mioNome          nome del giocatore, per l'intestazione e per "creata da te"
     * @param partite          l'elenco del modello: quando cambia, la lista si ridisegna da sola
     * @param richieste        le richieste di JOIN per le mie partite
     * @param miaRichiesta     la mia richiesta di JOIN in attesa (null se non ce n'è)
     * @param allaCreazione    cosa fare quando si preme "Crea partita"
     * @param allAggiornamento cosa fare quando si preme "Aggiorna"
     * @param allUnione        cosa fare quando si preme "Unisciti" (riceve la partita scelta)
     * @param allAccettazione  cosa fare quando si accetta una richiesta
     * @param alRifiuto        cosa fare quando si rifiuta una richiesta
     * @param allAnnullamento  cosa fare quando si annulla la mia richiesta
     */
    public LobbyView(String mioNome, ObservableList<PartitaInfo> partite, ObservableList<Richiesta> richieste,
                     ReadOnlyObjectProperty<PartitaInfo> miaRichiesta,
                     Runnable allaCreazione, Runnable allAggiornamento, Consumer<PartitaInfo> allUnione,
                     Consumer<Richiesta> allAccettazione, Consumer<Richiesta> alRifiuto,
                     Runnable allAnnullamento) {
        // --- Intestazione ---
        Label titolo = new Label("Partite");
        titolo.getStyleClass().add("titolo-lobby");
        Label giocatore = new Label("Giocatore: " + mioNome);
        giocatore.getStyleClass().add("sottotitolo");

        // --- Richieste di JOIN per le mie partite (visibili solo se ce ne sono) ---
        Label titoloRichieste = new Label("Richieste per le tue partite");
        titoloRichieste.getStyleClass().add("titolo-sezione");
        ListView<Richiesta> listaRichieste = new ListView<>(richieste);
        listaRichieste.getStyleClass().add("lista-partite");
        listaRichieste.setPrefHeight(120);
        listaRichieste.setCellFactory(v -> new CellaRichiesta(allAccettazione, alRifiuto));
        VBox sezioneRichieste = new VBox(6, titoloRichieste, listaRichieste);
        sezioneRichieste.getStyleClass().add("sezione-richieste");
        aggiornaVisibilita(sezioneRichieste, richieste);
        richieste.addListener((ListChangeListener<Richiesta>) c -> aggiornaVisibilita(sezioneRichieste, richieste));

        // --- La mia richiesta di JOIN in attesa (visibile solo se c'è) ---
        Label titoloMiaRichiesta = new Label("La tua richiesta");
        titoloMiaRichiesta.getStyleClass().add("titolo-sezione");
        Label testoMiaRichiesta = new Label();
        testoMiaRichiesta.setWrapText(true);
        Button pulsanteAnnulla = new Button("Annulla");
        pulsanteAnnulla.getStyleClass().add("secondario");
        pulsanteAnnulla.setOnAction(e -> allAnnullamento.run());
        Region spazioRichiesta = new Region();          // spinge "Annulla" a destra
        HBox.setHgrow(spazioRichiesta, Priority.ALWAYS);
        HBox rigaMiaRichiesta = new HBox(12, testoMiaRichiesta, spazioRichiesta, pulsanteAnnulla);
        rigaMiaRichiesta.setAlignment(Pos.CENTER_LEFT);
        rigaMiaRichiesta.getStyleClass().add("riga-richiesta");
        VBox sezioneMiaRichiesta = new VBox(6, titoloMiaRichiesta, rigaMiaRichiesta);
        sezioneMiaRichiesta.getStyleClass().add("sezione-richieste");
        Runnable aggiornaMiaRichiesta = () -> {
            PartitaInfo r = miaRichiesta.get();
            boolean ciE = r != null;
            sezioneMiaRichiesta.setVisible(ciE);
            sezioneMiaRichiesta.setManaged(ciE);
            if (ciE) {
                testoMiaRichiesta.setText("Partita #" + r.id() + " di " + r.creatore()
                        + ": in attesa di risposta. Annullala per chiederne un'altra.");
            }
        };
        aggiornaMiaRichiesta.run();
        miaRichiesta.addListener((oss, prima, dopo) -> aggiornaMiaRichiesta.run());

        // --- Elenco delle partite ---
        ListView<PartitaInfo> lista = new ListView<>(partite);
        lista.getStyleClass().add("lista-partite");
        lista.setPlaceholder(new Label("Nessuna partita disponibile: creane una!"));
        lista.setPrefHeight(260);
        lista.setCellFactory(v -> new CellaPartita(mioNome));   // come disegnare ogni riga

        // --- Pulsanti e barra dei messaggi ---
        Button pulsanteUnisciti = new Button("Unisciti");
        pulsanteUnisciti.getStyleClass().add("primario");
        pulsanteUnisciti.setDisable(true);   // si abilita selezionando una partita in attesa non mia
        pulsanteUnisciti.setOnAction(e -> {
            PartitaInfo scelta = lista.getSelectionModel().getSelectedItem();
            if (scelta != null) {
                allUnione.accept(scelta);
            }
        });
        // Ogni volta che cambia la selezione (o l'elenco), decido se "Unisciti" è cliccabile
        Runnable aggiornaUnisciti = () -> {
            PartitaInfo scelta = lista.getSelectionModel().getSelectedItem();
            boolean possibile = scelta != null
                    && scelta.stato().equals("IN_ATTESA")
                    && !scelta.creatore().equals(mioNome)
                    && miaRichiesta.get() == null;          // una richiesta alla volta
            pulsanteUnisciti.setDisable(!possibile);
        };
        lista.getSelectionModel().selectedItemProperty().addListener((oss, prima, dopo) -> aggiornaUnisciti.run());
        partite.addListener((ListChangeListener<PartitaInfo>) c -> aggiornaUnisciti.run());
        miaRichiesta.addListener((oss, prima, dopo) -> aggiornaUnisciti.run());

        Button pulsanteCrea = new Button("Crea partita");
        pulsanteCrea.getStyleClass().add("secondario");
        pulsanteCrea.setOnAction(e -> allaCreazione.run());

        Button pulsanteAggiorna = new Button("Aggiorna");
        pulsanteAggiorna.getStyleClass().add("secondario");
        pulsanteAggiorna.setOnAction(e -> allAggiornamento.run());

        HBox pulsanti = new HBox(10, pulsanteAggiorna, pulsanteCrea, pulsanteUnisciti);
        pulsanti.setAlignment(Pos.CENTER_RIGHT);

        messaggio.getStyleClass().add("info");
        messaggio.setWrapText(true);

        // --- Composizione della schermata ---
        VBox intestazione = new VBox(2, titolo, giocatore);
        VBox scheda = new VBox(14, intestazione, sezioneMiaRichiesta, sezioneRichieste, lista, pulsanti, messaggio);
        scheda.getStyleClass().add("scheda");
        scheda.setMaxWidth(620);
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

    /** La sezione delle richieste si vede (e occupa spazio) solo se ci sono richieste. */
    private static void aggiornaVisibilita(VBox sezione, ObservableList<Richiesta> richieste) {
        boolean ciSono = !richieste.isEmpty();
        sezione.setVisible(ciSono);
        sezione.setManaged(ciSono);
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

    /** Una richiesta di JOIN: "bob vuole giocare la partita #3" con i pulsanti Accetta e Rifiuta. */
    private static class CellaRichiesta extends ListCell<Richiesta> {
        private final Consumer<Richiesta> allAccettazione;
        private final Consumer<Richiesta> alRifiuto;

        CellaRichiesta(Consumer<Richiesta> allAccettazione, Consumer<Richiesta> alRifiuto) {
            this.allAccettazione = allAccettazione;
            this.alRifiuto = alRifiuto;
        }

        @Override
        protected void updateItem(Richiesta richiesta, boolean vuota) {
            super.updateItem(richiesta, vuota);
            if (vuota || richiesta == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            Label testo = new Label(richiesta.nome() + " vuole giocare la partita #" + richiesta.idPartita());
            testo.getStyleClass().add("creatore-partita");

            Region spazio = new Region();
            HBox.setHgrow(spazio, Priority.ALWAYS);

            Button accetta = new Button("Accetta");
            accetta.getStyleClass().addAll("primario", "piccolo");
            accetta.setOnAction(e -> allAccettazione.accept(richiesta));

            Button rifiuta = new Button("Rifiuta");
            rifiuta.getStyleClass().addAll("secondario", "piccolo");
            rifiuta.setOnAction(e -> alRifiuto.accept(richiesta));

            HBox riga = new HBox(8, testo, spazio, rifiuta, accetta);
            riga.setAlignment(Pos.CENTER_LEFT);
            riga.getStyleClass().addAll("riga-partita", "riga-richiesta");

            setText(null);
            setGraphic(riga);
        }
    }
}
