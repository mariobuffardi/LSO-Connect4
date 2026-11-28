package forza4.gui.views;

import forza4.model.ModelloPartita;
import forza4.rete.Protocollo;
import java.util.function.IntConsumer;
import javafx.animation.Interpolator;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

/**
 * Schermata di gioco: solo grafica.
 * Disegna la griglia 6x7 (un cerchio per casella), di chi è il turno e,
 * a fine partita, l'esito con i pulsanti "Rivincita" e "Torna alla lobby".
 * Quando l'utente clicca una colonna avvisa il PartitaController.
 * Ogni nuova pedina "cade" dall'alto fino alla sua casella (animazione).
 */
public class PartitaView {

    private static final double RAGGIO = 26;    // raggio di una pedina, in pixel
    private static final double SPAZIO = 8;     // spazio tra due caselle, in pixel
    private static final double PASSO = 2 * RAGGIO + SPAZIO;   // distanza tra il centro di due righe

    private final StackPane radice;
    private final Circle[][] caselle = new Circle[Protocollo.RIGHE][Protocollo.COLONNE];
    private final StackPane[][] celle = new StackPane[Protocollo.RIGHE][Protocollo.COLONNE];
    /* Cosa sta mostrando ora la schermata: serve a capire quale pedina è appena arrivata */
    private final char[][] mostrate = new char[Protocollo.RIGHE][Protocollo.COLONNE];

    private final Label etichettaTurno = new Label();
    private final Label etichettaEsito = new Label();
    private final Label messaggio = new Label();
    private final Button pulsanteRivincita = new Button("Rivincita");
    private final Button pulsanteTorna = new Button("Torna alla lobby");
    private final Button pulsanteAbbandona = new Button("Abbandona");
    private final HBox pannelloFine;

    private boolean possoMuovere = false;    // aggiornato da aggiorna(): serve per l'evidenziazione
    private int cadute = 0;                  // quante animazioni di caduta sono in corso
    private ModelloPartita ultimo;           // l'ultimo modello ricevuto (per finire dopo le animazioni)

    /**
     * @param modello       i dati iniziali (ID, colore, avversario)
     * @param allaMossa     cosa fare quando si clicca una colonna (riceve il numero della colonna)
     * @param allaRivincita cosa fare quando si preme "Rivincita"
     * @param alRitorno     cosa fare quando si preme "Torna alla lobby"
     * @param allAbbandono  cosa fare quando si conferma "Abbandona" (durante la partita)
     */
    public PartitaView(ModelloPartita modello, IntConsumer allaMossa, Runnable allaRivincita, Runnable alRitorno,
                       Runnable allAbbandono) {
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

        // --- Pulsante "Abbandona": c'è finché si gioca, chiede conferma prima di uscire ---
        pulsanteAbbandona.getStyleClass().addAll("secondario", "piccolo");
        pulsanteAbbandona.setOnAction(e -> {
            if (confermaAbbandono(modello.getAvversario())) {
                allAbbandono.run();
            }
        });
        Region spazio = new Region();               // spinge il pulsante a destra
        HBox.setHgrow(spazio, Priority.ALWAYS);
        HBox rigaTurno = new HBox(10, etichettaTurno, spazio, pulsanteAbbandona);
        rigaTurno.setAlignment(Pos.CENTER_LEFT);

        // --- La griglia di cerchi ---
        GridPane griglia = new GridPane();
        griglia.setHgap(SPAZIO);
        griglia.setVgap(SPAZIO);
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
                mostrate[r][c] = '.';
                griglia.add(cella, c, r);   // GridPane: prima la colonna, poi la riga
            }
        }
        /* La griglia "taglia" (clip) tutto ciò che esce dai suoi bordi:
           così una pedina che cade sembra entrare dall'alto della tavola. */
        Rectangle ritaglio = new Rectangle();
        ritaglio.widthProperty().bind(griglia.widthProperty());
        ritaglio.heightProperty().bind(griglia.heightProperty());
        griglia.setClip(ritaglio);

        // La tavola blu attorno alla griglia (lo sfondo e l'ombra sono nel CSS)
        StackPane tavola = new StackPane(griglia);
        tavola.getStyleClass().add("tavola");
        tavola.setMaxSize(StackPane.USE_PREF_SIZE, StackPane.USE_PREF_SIZE);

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
        intestazione.setAlignment(Pos.CENTER_LEFT);
        VBox scheda = new VBox(14, intestazione, rigaTurno, tavola,
                etichettaEsito, pannelloFine, messaggio);
        scheda.setAlignment(Pos.TOP_CENTER);
        scheda.getStyleClass().add("scheda");
        scheda.setMaxWidth(VBox.USE_PREF_SIZE);
        scheda.setMaxHeight(VBox.USE_PREF_SIZE);

        radice = new StackPane(scheda);
        radice.getStyleClass().add("sfondo");
    }

    public Parent getRadice() {
        return radice;
    }

    /** Ridisegna tutto dal modello: griglia (con la caduta della pedina nuova), turno, esito e pulsanti. */
    public void aggiorna(ModelloPartita m) {
        ultimo = m;

        // 1. Le pedine: confronto con quello che sto mostrando per trovare la pedina nuova
        int nuove = 0, rigaNuova = -1, colonnaNuova = -1;
        for (int r = 0; r < Protocollo.RIGHE; r++) {
            for (int c = 0; c < Protocollo.COLONNE; c++) {
                char valore = m.casella(r, c);
                if (valore != mostrate[r][c]) {
                    if (mostrate[r][c] == '.' && valore != '.') {   // qui prima era vuoto: pedina nuova
                        nuove++;
                        rigaNuova = r;
                        colonnaNuova = c;
                    }
                    mostrate[r][c] = valore;
                    caselle[r][c].getStyleClass().setAll(classePedina(valore));
                    caselle[r][c].setTranslateY(0);
                }
            }
        }
        if (nuove == 1) {
            animaCaduta(rigaNuova, colonnaNuova);   // una mossa: la faccio cadere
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

        // "Abbandona" serve solo mentre si gioca; a fine partita c'è "Torna alla lobby"
        pulsanteAbbandona.setVisible(!m.isFinita());

        // 3. Esito e pulsanti: se una pedina sta ancora cadendo, aspetto che atterri
        if (cadute == 0) {
            aggiornaFine(m);
        }
    }

    /**
     * La pedina in (riga, colonna) parte sopra la tavola e scende fino alla sua casella.
     * Si sposta con translateY (spostamento verticale): parte da un valore negativo (più in alto)
     * e arriva a 0 (la sua posizione normale). Alla fine fa un piccolo rimbalzo.
     */
    private void animaCaduta(int riga, int colonna) {
        Circle pedina = caselle[riga][colonna];
        double partenza = -(riga + 1) * PASSO;   // una casella sopra la riga più alta

        TranslateTransition caduta = new TranslateTransition(Duration.millis(180 + 70 * riga), pedina);
        caduta.setFromY(partenza);
        caduta.setToY(0);
        caduta.setInterpolator(Interpolator.EASE_IN);   // accelera, come un oggetto che cade

        TranslateTransition su = new TranslateTransition(Duration.millis(70), pedina);
        su.setToY(-8);
        su.setInterpolator(Interpolator.EASE_OUT);
        TranslateTransition giu = new TranslateTransition(Duration.millis(70), pedina);
        giu.setToY(0);
        giu.setInterpolator(Interpolator.EASE_IN);

        SequentialTransition tutto = new SequentialTransition(caduta, su, giu);   // una dopo l'altra
        cadute++;
        tutto.setOnFinished(e -> {
            cadute--;
            if (cadute == 0 && ultimo != null) {
                aggiornaFine(ultimo);   // ora si può mostrare l'esito
            }
        });
        pedina.setTranslateY(partenza);   // la sposto in alto subito, prima del primo fotogramma
        tutto.play();
    }

    /** Esito della partita e pulsanti di fine partita. */
    private void aggiornaFine(ModelloPartita m) {
        boolean finita = m.isFinita();
        etichettaEsito.setVisible(finita);
        etichettaEsito.setManaged(finita);
        pannelloFine.setVisible(finita);
        pannelloFine.setManaged(finita);
        if (finita) {
            switch (m.getEsito()) {
                case VITTORIA -> etichettaEsito.setText(m.isVintaATavolino() ? "Hai vinto a tavolino!" : "Hai vinto!");
                case SCONFITTA -> etichettaEsito.setText("Hai perso");
                default -> etichettaEsito.setText("Pareggio: la griglia è piena");
            }
            etichettaEsito.getStyleClass().setAll("label", "esito", classeEsito(m.getEsito()));
        }
        // La rivincita si può chiedere una sola volta, e solo se l'avversario c'è ancora
        pulsanteRivincita.setDisable(m.isRivincitaChiesta() || m.isAvversarioUscito());
    }

    /** Finestra di conferma: true se l'utente vuole davvero abbandonare. */
    private static boolean confermaAbbandono(String avversario) {
        Alert conferma = new Alert(Alert.AlertType.CONFIRMATION);
        conferma.setTitle("Abbandona la partita");
        conferma.setHeaderText("Vuoi davvero abbandonare la partita?");
        conferma.setContentText("La vittoria andrà " + (avversario.isEmpty() ? "al tuo avversario" : "a " + avversario) + ".");
        ButtonType si = new ButtonType("Abbandona", ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("Continua a giocare", ButtonBar.ButtonData.CANCEL_CLOSE);
        conferma.getButtonTypes().setAll(no, si);
        return conferma.showAndWait().orElse(no) == si;   // aspetta la scelta dell'utente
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
