package forza4.gui.views;

import forza4.gui.Navigatore;
import forza4.gui.PartitaInfo;
import javafx.collections.FXCollections;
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
 * Lobby: l'elenco delle partite e il pulsante per crearne una nuova.
 * All'apertura chiede LIST; poi si aggiorna da sola con i messaggi del server:
 *   GAMES ...         -> elenco completo
 *   NEW_GAME id nome  -> una partita in più
 *   GAME_REMOVED id   -> una partita in meno
 *   GAME_BUSY id      -> la partita è in corso
 *   GAME_OVER id      -> la partita è terminata
 * Il pulsante per unirsi a una partita arriva con JOIN.
 */
public class LobbyView {

    public static Parent crea(Navigatore navigatore) {
        String mioNome = navigatore.getNomeGiocatore();

        // --- Intestazione ---
        Label titolo = new Label("Partite");
        titolo.getStyleClass().add("titolo-lobby");
        Label giocatore = new Label("Giocatore: " + mioNome);
        giocatore.getStyleClass().add("sottotitolo");

        // --- Elenco delle partite ---
        // ObservableList: quando cambia, la ListView si ridisegna da sola
        ObservableList<PartitaInfo> partite = FXCollections.observableArrayList();
        ListView<PartitaInfo> lista = new ListView<>(partite);
        lista.getStyleClass().add("lista-partite");
        lista.setPlaceholder(new Label("Nessuna partita disponibile: creane una!"));
        lista.setPrefHeight(300);
        lista.setCellFactory(v -> new CellaPartita(mioNome));   // come disegnare ogni riga

        // --- Pulsanti e barra dei messaggi ---
        Button pulsanteCrea = new Button("Crea partita");
        pulsanteCrea.getStyleClass().add("primario");
        Button pulsanteAggiorna = new Button("Aggiorna");
        pulsanteAggiorna.getStyleClass().add("secondario");
        HBox pulsanti = new HBox(10, pulsanteAggiorna, pulsanteCrea);
        pulsanti.setAlignment(Pos.CENTER_RIGHT);

        Label messaggio = new Label();
        messaggio.getStyleClass().add("info");

        pulsanteCrea.setOnAction(e -> navigatore.invia("CREATE"));
        pulsanteAggiorna.setOnAction(e -> navigatore.invia("LIST"));

        // --- Messaggi del server (arrivano già sul thread di JavaFX, vedi Navigatore) ---
        navigatore.setGestoreMessaggi(msg -> {
            String[] parti = msg.split(" ");
            try {
                switch (parti[0]) {
                    case "GAMES":
                        partite.clear();
                        for (int k = 1; k < parti.length; k++) {
                            String[] campi = parti[k].split(":");   // id:creatore:stato
                            if (campi.length == 3) {
                                partite.add(new PartitaInfo(Integer.parseInt(campi[0]), campi[1], campi[2]));
                            }
                        }
                        break;
                    case "NEW_GAME": {
                        int id = Integer.parseInt(parti[1]);
                        partite.removeIf(p -> p.id() == id);
                        partite.add(new PartitaInfo(id, parti[2], "IN_ATTESA"));
                        if (parti[2].equals(mioNome)) {
                            mostraInfo(messaggio, "Hai creato la partita #" + id + ": in attesa di un avversario");
                        }
                        break;
                    }
                    case "GAME_REMOVED": {
                        int id = Integer.parseInt(parti[1]);
                        partite.removeIf(p -> p.id() == id);
                        break;
                    }
                    case "GAME_BUSY":
                        cambiaStato(partite, Integer.parseInt(parti[1]), "IN_CORSO");
                        break;
                    case "GAME_OVER":
                        cambiaStato(partite, Integer.parseInt(parti[1]), "TERMINATA");
                        break;
                    case "ERR":
                        mostraErrore(messaggio, testoErrore(parti.length > 1 ? parti[1] : "", msg));
                        break;
                    default:
                        // "OK" e i messaggi delle fasi successive: per ora niente da fare
                        break;
                }
            } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                // Messaggio malformato: lo ignoro
            }
        });
        navigatore.invia("LIST");   // primo elenco delle partite

        // --- Composizione della schermata ---
        VBox intestazione = new VBox(2, titolo, giocatore);
        VBox scheda = new VBox(16, intestazione, lista, pulsanti, messaggio);
        scheda.getStyleClass().add("scheda");
        scheda.setMaxWidth(600);
        scheda.setMaxHeight(VBox.USE_PREF_SIZE);

        StackPane radice = new StackPane(scheda);
        radice.getStyleClass().add("sfondo");
        return radice;
    }

    /** Sostituisce la partita con quell'ID con una copia nel nuovo stato. */
    private static void cambiaStato(ObservableList<PartitaInfo> partite, int id, String stato) {
        for (int k = 0; k < partite.size(); k++) {
            PartitaInfo p = partite.get(k);
            if (p.id() == id) {
                partite.set(k, new PartitaInfo(id, p.creatore(), stato));
            }
        }
    }

    private static void mostraInfo(Label etichetta, String testo) {
        etichetta.getStyleClass().setAll("label", "info");
        etichetta.setText(testo);
    }

    private static void mostraErrore(Label etichetta, String testo) {
        etichetta.getStyleClass().setAll("label", "errore");
        etichetta.setText(testo);
    }

    /** Trasforma il codice di un ERR in un testo per l'utente. */
    private static String testoErrore(String codice, String msg) {
        switch (codice) {
            case "ALREADY_IN_GAME": return "Stai già giocando una partita";
            case "SERVER_FULL":     return "Il server ha raggiunto il numero massimo di partite";
            case "NOT_LOGGED":      return "Devi prima effettuare l'accesso";
            default:                return "Errore dal server: " + msg;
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

            Label stato = new Label(partita.statoLeggibile());
            stato.getStyleClass().addAll("etichetta-stato", partita.classeStato());

            HBox riga = new HBox(12, id, creatore, spazio, stato);
            riga.setAlignment(Pos.CENTER_LEFT);
            riga.getStyleClass().add("riga-partita");

            setText(null);
            setGraphic(riga);
        }
    }
}
