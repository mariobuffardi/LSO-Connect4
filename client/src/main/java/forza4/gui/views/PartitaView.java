package forza4.gui.views;

import forza4.model.ModelloPartita;
import forza4.rete.Protocollo;
import java.util.function.IntConsumer;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

/**
 * Schermata di gioco: solo grafica.
 * Disegna la griglia 6x7 (un cerchio per casella), di chi è il turno e,
 * a fine partita, l'esito con i pulsanti "Rivincita" e "Torna alla lobby".
 * Quando l'utente clicca una colonna avvisa il PartitaController.
 */
public class PartitaView {

    private static final double RAGGIO = 26;   // raggio di una pedina, in pixel

    private final StackPane radice;
    private final Circle[][] caselle = new Circle[Protocollo.RIGHE][Protocollo.COLONNE];
    private final StackPane[][] celle = new StackPane[Protocollo.RIGHE][Protocollo.COLONNE];
    private final Label etichettaTurno = new Label();
    private final Label etichettaEsito = new Label();
    private final Label messaggio = new Label();
    private final Button pulsanteRivincita = new Button("Rivincita");
    private final Button pulsanteTorna = new Button("Torna alla lobby");
    private final HBox pannelloFine;

    private boolean possoMuovere = false;   // aggiornato da aggiorna(): serve per l'evidenziazione

    /**
     * @param modello       i dati iniziali (ID, colore, avversario)
     * @param allaMossa     cosa fare quando si clicca una colonna (riceve il numero della colonna)
     * @param allaRivincita cosa fare quando si preme "Rivincita"
     * @param alRitorno     cosa fare quando si preme "Torna alla lobby"
     */
    public PartitaView(ModelloPartita modello, IntConsumer allaMossa, Runnable allaRivincita, Runnable alRitorno) {
        // --- Intestazione: numero della partita e chi gioca con quale colore ---
        Label titolo = new Label("Partita #" + modello.getId());
        titolo.getStyleClass().add("titolo-lobby");

        Circle mioSegno = new Circle(9);
        mioSegno.getStyleClass().addAll("pedina", classePedina(modello.getMioColore()));
        String avversario = modello.getAvversario().isEmpty() ? "" : "  contro " + modello.getAvversario();
        Label chi = new Label("Tu giochi con il " + nomeColore(modello.getMioColore()) + avversario);
        chi.getStyleClass().add("sottotitolo");
        HBox giocatori = new HBox(8, mioSegno, chi);
        giocatori.setAlignment(Pos.CENTER_LEFT);

        etichettaTurno.getStyleClass().add("turno");

        // --- La tavola: una griglia di cerchi su sfondo blu ---
        GridPane tavola = new GridPane();
        tavola.getStyleClass().add("tavola");
        tavola.setHgap(8);
        tavola.setVgap(8);
        for (int r = 0; r < Protocollo.RIGHE; r++) {
            for (int c = 0; c < Protocollo.COLONNE; c++) {
                Circle cerchio = new Circle(RAGGIO);
                cerchio.getStyleClass().add("foro");
                StackPane cella = new StackPane(cerchio);
                cella.getStyleClass().add("cella");

                final int colonna = c;   // le lambda vogliono variabili "final"
                cella.setOnMouseClicked(e -> allaMossa.accept(colonna));
                cella.setOnMouseEntered(e -> evidenziaColonna(colonna, true));
                cella.setOnMouseExited(e -> evidenziaColonna(colonna, false));

                caselle[r][c] = cerchio;
                celle[r][c] = cella;
                tavola.add(cella, c, r);   // GridPane: prima la colonna, poi la riga
            }
        }
        StackPane contenitoreTavola = new StackPane(tavola);
        contenitoreTavola.setAlignment(Pos.CENTER);

        // --- Fine partita: esito e pulsanti (nascosti finché si gioca) ---
        etichettaEsito.getStyleClass().add("esito");
        pulsanteRivincita.getStyleClass().add("primario");
        pulsanteRivincita.setOnAction(e -> allaRivincita.run());
        pulsanteTorna.getStyleClass().add("secondario");
        pulsanteTorna.setOnAction(e -> alRitorno.run());
        pannelloFine = new HBox(10, pulsanteTorna, pulsanteRivincita);
        pannelloFine.setAlignment(Pos.CENTER);

        messaggio.getStyleClass().add("info");
        messaggio.setWrapText(true);

        // --- Composizione ---
        VBox intestazione = new VBox(4, titolo, giocatori);
        VBox scheda = new VBox(14, intestazione, etichettaTurno, contenitoreTavola,
                etichettaEsito, pannelloFine, messaggio);
        scheda.setAlignment(Pos.TOP_CENTER);
        intestazione.setAlignment(Pos.CENTER_LEFT);
        scheda.getStyleClass().add("scheda");
        scheda.setMaxWidth(VBox.USE_PREF_SIZE);
        scheda.setMaxHeight(VBox.USE_PREF_SIZE);

        radice = new StackPane(scheda);
        radice.getStyleClass().add("sfondo");
    }

    public Parent getRadice() {
        return radice;
    }

    /** Ridisegna tutto dal modello: griglia, turno, esito e pulsanti. */
    public void aggiorna(ModelloPartita m) {
        // 1. Le pedine
        for (int r = 0; r < Protocollo.RIGHE; r++) {
            for (int c = 0; c < Protocollo.COLONNE; c++) {
                caselle[r][c].getStyleClass().setAll(classePedina(m.casella(r, c)));
            }
        }

        // 2. Di chi è il turno
        possoMuovere = m.possoMuovere();
        if (m.isFinita()) {
            etichettaTurno.setText("Partita finita");
            etichettaTurno.getStyleClass().setAll("label", "turno");
        } else if (m.isMioTurno()) {
            etichettaTurno.setText("Tocca a te: scegli una colonna");
            etichettaTurno.getStyleClass().setAll("label", "turno", "turno-mio");
        } else {
            etichettaTurno.setText(m.getAvversario().isEmpty()
                    ? "Turno dell'avversario" : "Turno di " + m.getAvversario());
            etichettaTurno.getStyleClass().setAll("label", "turno");
        }

        // 3. L'esito e i pulsanti di fine partita
        boolean finita = m.isFinita();
        etichettaEsito.setVisible(finita);
        etichettaEsito.setManaged(finita);
        pannelloFine.setVisible(finita);
        pannelloFine.setManaged(finita);
        if (finita) {
            switch (m.getEsito()) {
                case VITTORIA -> etichettaEsito.setText(m.isAvversarioUscito() ? "Hai vinto a tavolino!" : "Hai vinto!");
                case SCONFITTA -> etichettaEsito.setText("Hai perso");
                default -> etichettaEsito.setText("Pareggio: la griglia è piena");
            }
            etichettaEsito.getStyleClass().setAll("label", "esito", classeEsito(m.getEsito()));
        }
        // La rivincita si può chiedere una sola volta, e solo se l'avversario c'è ancora
        pulsanteRivincita.setDisable(m.isRivincitaChiesta() || m.isAvversarioUscito());
    }

    /** Messaggio informativo sotto la griglia. */
    public void mostraInfo(String testo) {
        messaggio.getStyleClass().setAll("label", "info");
        messaggio.setText(testo);
    }

    /** Messaggio di errore, in rosso. */
    public void mostraErrore(String testo) {
        messaggio.getStyleClass().setAll("label", "errore");
        messaggio.setText(testo);
    }

    /** Quando il mouse passa su una colonna (e tocca a me) la colonna si illumina. */
    private void evidenziaColonna(int colonna, boolean accesa) {
        for (int r = 0; r < Protocollo.RIGHE; r++) {
            StackPane cella = celle[r][colonna];
            cella.getStyleClass().remove("cella-attiva");
            if (accesa && possoMuovere) {
                cella.getStyleClass().add("cella-attiva");
            }
        }
    }

    private static String classePedina(char casella) {
        switch (casella) {
            case 'R': return "pedina-rossa";
            case 'G': return "pedina-gialla";
            default:  return "foro";
        }
    }

    private static String nomeColore(char colore) {
        return colore == 'R' ? "rosso" : "giallo";
    }

    private static String classeEsito(ModelloPartita.Esito esito) {
        switch (esito) {
            case VITTORIA:  return "esito-vittoria";
            case SCONFITTA: return "esito-sconfitta";
            default:        return "esito-pareggio";
        }
    }
}
