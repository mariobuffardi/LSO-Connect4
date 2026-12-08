package forza4.gui.views;

import forza4.model.ModelloPartita;
import forza4.rete.Protocollo;
import java.util.function.IntConsumer;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Group;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.effect.InnerShadow;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.Shape;
import javafx.util.Duration;

/**
 * Schermata di gioco: solo grafica. Mostra i dati di ModelloPartita e,
 * quando l'utente clicca una colonna o un pulsante, avvisa il PartitaController.
 *
 * La tavola è fatta a strati, come il gioco vero:
 *   1. il fondo chiaro (si vede dai buchi vuoti)
 *   2. le pedine
 *   3. la faccia blu della tavola, con 42 buchi ritagliati
 * Così una pedina che cade passa DIETRO la faccia blu e si vede solo attraverso i buchi.
 * Sopra la tavola c'è la pedina "fantasma", che segue la colonna sotto il mouse.
 *
 * A fine partita compare un pannello sopra la tavola (esito, Rivincita, Torna alla lobby).
 * Lo stile è in stile.css, classi che iniziano con "partita-".
 */
public final class PartitaView {

    // ---- Misure della tavola, in pixel ----
    private static final double RAGGIO = 21;                    // raggio di una pedina
    private static final double SPAZIO = 8;                     // spazio tra due buchi
    private static final double PASSO = 2 * RAGGIO + SPAZIO;    // distanza tra i centri di due buchi
    private static final double BORDO = 10;                     // bordo blu attorno ai buchi
    private static final double FANTASMA = PASSO;               // altezza della fascia sopra la tavola
    private static final double LARGHEZZA = Protocollo.COLONNE * PASSO + SPAZIO + 2 * BORDO;
    private static final double ALTEZZA_TAVOLA = Protocollo.RIGHE * PASSO + SPAZIO + 2 * BORDO;

    /** Gravità: la velocità cresce col tempo (t al quadrato), come un oggetto che cade. */
    private static final Interpolator GRAVITA = new Interpolator() {
        @Override
        protected double curve(double t) {
            return t * t;
        }
    };

    private final BorderPane radice = new BorderPane();
    private final String avversario;
    private final char mioColore;

    // ---- Tavola ----
    private final Pane strato = new Pane();    // dove stanno le pedine (dietro la faccia blu)
    private final Pane sopra = new Pane();     // sopra la faccia blu: la fila vincente evidenziata
    private boolean filaMostrata = false;      // l'animazione della fila è già partita
    private boolean filaInCorso = false;       // l'animazione della fila sta andando
    private final Circle[][] pedine = new Circle[Protocollo.RIGHE][Protocollo.COLONNE];
    private final char[][] mostrate = new char[Protocollo.RIGHE][Protocollo.COLONNE];   // pedine ora sulla tavola
    private final Circle fantasma = new Circle(RAGGIO);
    private boolean possoMuovere = false;     // copia di ModelloPartita.possoMuovere()
    private int cadute = 0;               // quante pedine stanno ancora cadendo
    private ModelloPartita ultimo;        // l'ultimo modello ricevuto (per l'esito dopo la caduta)

    // ---- Turno e messaggi ----
    private final HBox bandaTurno;
    private final Circle pallinoTurno = new Circle(11);
    private final Label sopraTurno = new Label();
    private final Label titoloTurno = new Label();
    private final Label destraTurno = new Label();
    private final Label aiuto = new Label();
    private final Label messaggio = new Label();
    private final Button pulsanteAbbandona = new Button("Abbandona");

    // ---- Pannelli sopra la tavola (fine partita, conferma abbandono) ----
    private final StackPane centro;
    private final Node contenutoCentro;
    private final StackPane velo = new StackPane();
    private final VBox pannelloFine;
    private final VBox pannelloConferma;
    private final StackPane iconaFine = new StackPane();
    private final Label titoloFine = new Label();
    private final Label testoFine = new Label();
    private final HBox attesaRivincita;
    private final Button pulsanteRivincita = new Button("Rivincita");
    private final Button pulsanteTorna = new Button("Torna alla lobby");

    /**
     * @param modello       i dati iniziali (ID, colore, avversario)
     * @param mioNome       il mio nome, per le schede dei giocatori
     * @param allaMossa     cosa fare quando si clicca una colonna (riceve il numero della colonna)
     * @param allaRivincita cosa fare quando si preme "Rivincita"
     * @param alRitorno     cosa fare quando si preme "Torna alla lobby"
     * @param allAbbandono  cosa fare quando si conferma "Abbandona"
     */
    public PartitaView(ModelloPartita modello, String mioNome, IntConsumer allaMossa,
                       Runnable allaRivincita, Runnable alRitorno, Runnable allAbbandono) {
        this.avversario = modello.getAvversario().isEmpty() ? "l'avversario" : modello.getAvversario();
        this.mioColore = modello.getMioColore();
        for (char[] riga : mostrate) {
            java.util.Arrays.fill(riga, '.');
        }

        radice.getStyleClass().add("partita-sfondo");
        radice.setTop(intestazione(modello, mioNome));
        radice.setBottom(piede());

        // --- Banda del turno, tavola, riga di aiuto ---
        bandaTurno = bandaTurno();
        aiuto.getStyleClass().add("partita-aiuto");
        VBox gioco = new VBox(10, bandaTurno, tavola(allaMossa), aiuto);
        gioco.setAlignment(Pos.TOP_CENTER);
        gioco.setPadding(new Insets(14, 16, 10, 16));
        contenutoCentro = gioco;

        // --- Pannelli sopra la tavola ---
        attesaRivincita = attesaRivincita();
        pannelloFine = pannelloFine(alRitorno, allaRivincita);
        pannelloConferma = pannelloConferma(allAbbandono);
        velo.getChildren().addAll(pannelloFine, pannelloConferma);
        velo.getStyleClass().add("partita-velo");
        mostra(pannelloFine, false);
        mostra(pannelloConferma, false);
        mostra(velo, false);

        centro = new StackPane(gioco, velo);
        radice.setCenter(centro);

        pulsanteAbbandona.setOnAction(e -> apriConferma());
    }

    public Parent getRadice() {
        return radice;
    }

    // =====================================================================
    // Aggiornamento dal modello
    // =====================================================================

    /** Ridisegna tutto dal modello: pedine (con la caduta di quella nuova), turno, esito. */
    public void aggiorna(ModelloPartita m) {
        ultimo = m;

        // 1. Pedine: il confronto con quelle già mostrate trova quella nuova
        int nuove = 0, rigaNuova = -1, colonnaNuova = -1;
        for (int r = 0; r < Protocollo.RIGHE; r++) {
            for (int c = 0; c < Protocollo.COLONNE; c++) {
                char valore = m.casella(r, c);
                if (valore == mostrate[r][c]) {
                    continue;
                }
                if (mostrate[r][c] == '.' && valore != '.') {
                    nuove++;
                    rigaNuova = r;
                    colonnaNuova = c;
                }
                mettiPedina(r, c, valore);
            }
        }
        if (nuove == 1) {
            animaCaduta(rigaNuova, colonnaNuova);   // una mossa: la pedina cade
        }

        // 2. Turno
        possoMuovere = m.possoMuovere();
        aggiornaTurno(m);
        if (!possoMuovere) {
            fantasma.setVisible(false);
        }
        pulsanteAbbandona.setDisable(m.isFinita());

        // 3. Esito: se una pedina sta ancora cadendo, si aspetta che atterri
        if (cadute == 0) {
            aggiornaFine(m);
        }
    }

    /** Messaggio informativo (in basso a destra). Vuoto = nessun messaggio. */
    public void mostraInfo(String testo) {
        messaggio.getStyleClass().setAll("label", "partita-messaggio");
        messaggio.setText(testo);
    }

    /** Messaggio di errore, in rosso (in basso a destra). */
    public void mostraErrore(String testo) {
        messaggio.getStyleClass().setAll("label", "partita-messaggio", "partita-messaggio-errore");
        messaggio.setText(testo);
    }

    private void aggiornaTurno(ModelloPartita m) {
        bandaTurno.getStyleClass().setAll("partita-turno");
        if (m.isFinita()) {
            pallinoTurno.getStyleClass().setAll("partita-pallino-spento");
            sopraTurno.setText("PARTITA CONCLUSA");
            titoloTurno.setText("Partita terminata");
            destraTurno.setText("");
            aiuto.setText("");
        } else if (m.isMioTurno()) {
            bandaTurno.getStyleClass().add("partita-turno-mio");
            pallinoTurno.getStyleClass().setAll(classePedina(mioColore));
            sopraTurno.setText("È IL TUO MOMENTO");
            titoloTurno.setText("Tocca a te");
            destraTurno.setText("Scegli una colonna");
            aiuto.setText("Passa su una colonna e clicca per lasciare la pedina");
        } else {
            pallinoTurno.getStyleClass().setAll(classePedina(altroColore(mioColore)));
            sopraTurno.setText("AVVERSARIO");
            titoloTurno.setText("Tocca a " + avversario);
            destraTurno.setText("Attendi la sua mossa...");
            aiuto.setText("La griglia si aggiornerà appena " + avversario + " avrà giocato");
        }
    }

    /** Pannello di fine partita: esito, testo e pulsanti secondo lo stato del modello. */
    private void aggiornaFine(ModelloPartita m) {
        if (!m.isFinita()) {
            if (pannelloFine.isVisible()) {
                chiudiVelo();   // rivincita accettata: si ricomincia
            }
            sopra.getChildren().clear();   // via l'evidenziazione della partita precedente
            filaMostrata = false;
            return;
        }
        // Prima dell'esito, se qualcuno ha fatto quattro, parte l'animazione della fila
        if (filaInCorso) {
            return;   // l'esito arriva quando l'animazione finisce
        }
        if (m.getFilaVincente() != null && !filaMostrata) {
            filaMostrata = true;
            filaInCorso = true;
            animaFila(m.getFilaVincente(), () -> {
                filaInCorso = false;
                aggiornaFine(ultimo);
            });
            return;
        }
        String icona;
        switch (m.getEsito()) {
            case VITTORIA -> {
                icona = "vittoria";
                titoloFine.setText("Hai vinto!");
                testoFine.setText(m.isVintaATavolino()
                        ? avversario + " ha abbandonato la partita."
                        : "Quattro pedine in fila. Ottima partita!");
            }
            case SCONFITTA -> {
                icona = "sconfitta";
                titoloFine.setText("Hai perso");
                testoFine.setText("Questa volta ha vinto " + avversario + ". Ritenta?");
            }
            default -> {
                icona = "pareggio";
                titoloFine.setText("Pareggio");
                testoFine.setText("La griglia è piena: una sfida combattuta!");
            }
        }
        titoloFine.getStyleClass().setAll("label", "partita-fine-titolo", "partita-fine-" + icona);
        iconaFine.getChildren().setAll(icona(icona));
        iconaFine.getStyleClass().setAll("partita-icona", "partita-icona-" + icona);

        // Rivincita: chiesta (si aspetta l'altro) o impossibile (l'altro è uscito)
        boolean uscito = m.isAvversarioUscito();
        boolean chiesta = m.isRivincitaChiesta();
        if (uscito && !m.isVintaATavolino()) {
            testoFine.setText(avversario + " è tornato alla lobby: la rivincita non è più possibile.");
        } else if (chiesta) {
            testoFine.setText("Rivincita chiesta: aspetta la risposta di " + avversario);
        }
        mostra(pulsanteRivincita, !uscito);
        mostra(attesaRivincita, chiesta && !uscito);
        pulsanteRivincita.setDisable(chiesta);
        pulsanteRivincita.setText(chiesta ? "Rivincita richiesta" : "Rivincita");

        apriVelo(pannelloFine);
    }

    // =====================================================================
    // La tavola
    // =====================================================================

    private Node tavola(IntConsumer allaMossa) {
        double yTavola = FANTASMA;

        // 1. Fondo chiaro: è quello che si vede dai buchi vuoti
        Rectangle fondo = new Rectangle(0, yTavola, LARGHEZZA, ALTEZZA_TAVOLA);
        fondo.setArcWidth(22);
        fondo.setArcHeight(22);
        fondo.getStyleClass().add("partita-fondo-buchi");

        // 2. Le pedine stanno nello strato (vuoto all'inizio)
        strato.setPickOnBounds(false);

        // 3. La faccia blu: un rettangolo arrotondato a cui si tolgono (subtract) i 42 cerchi
        Rectangle piena = new Rectangle(0, yTavola, LARGHEZZA, ALTEZZA_TAVOLA);
        piena.setArcWidth(22);
        piena.setArcHeight(22);
        Shape faccia = piena;
        for (int r = 0; r < Protocollo.RIGHE; r++) {
            for (int c = 0; c < Protocollo.COLONNE; c++) {
                faccia = Shape.subtract(faccia, new Circle(centroX(c), centroY(r), RAGGIO));
            }
        }
        faccia.getStyleClass().add("partita-faccia");
        // Ombra interna (profondità dei buchi) sopra un'ombra esterna (la tavola si stacca dallo sfondo)
        DropShadow ombra = new DropShadow(18, 0, 6, Color.rgb(30, 45, 120, 0.30));
        InnerShadow profondita = new InnerShadow(6, 0, 2, Color.rgb(10, 20, 80, 0.55));
        profondita.setInput(ombra);
        faccia.setEffect(profondita);
        faccia.setMouseTransparent(true);

        // La pedina fantasma, sopra la tavola, segue il mouse
        fantasma.setCenterY(FANTASMA / 2);
        fantasma.getStyleClass().addAll(classePedina(mioColore), "partita-fantasma");
        fantasma.getStrokeDashArray().addAll(4.0, 4.0);
        fantasma.setVisible(false);
        fantasma.setMouseTransparent(true);

        sopra.setMouseTransparent(true);
        Pane area = new Pane(fondo, strato, faccia, sopra, fantasma);
        area.setPrefSize(LARGHEZZA, FANTASMA + ALTEZZA_TAVOLA);
        area.setMinSize(LARGHEZZA, FANTASMA + ALTEZZA_TAVOLA);
        area.setMaxSize(LARGHEZZA, FANTASMA + ALTEZZA_TAVOLA);
        // Le pedine che cadono non devono uscire dall'area
        area.setClip(new Rectangle(-30, 0, LARGHEZZA + 60, FANTASMA + ALTEZZA_TAVOLA + 30));

        // Mouse: il fantasma segue la colonna, il clic manda la mossa
        area.setOnMouseMoved(e -> seguiMouse(e.getX()));
        area.setOnMouseExited(e -> fantasma.setVisible(false));
        area.setOnMouseClicked(e -> {
            int colonna = colonnaDa(e.getX());
            if (colonna >= 0 && possoMuovere) {
                fantasma.setVisible(false);
                allaMossa.accept(colonna);
            }
        });
        return area;
    }

    private void seguiMouse(double x) {
        int colonna = colonnaDa(x);
        boolean visibile = possoMuovere && colonna >= 0;
        fantasma.setVisible(visibile);
        strato.getParent().setCursor(visibile ? Cursor.HAND : Cursor.DEFAULT);
        if (visibile) {
            fantasma.setCenterX(centroX(colonna));
        }
    }

    /** Colonna sotto la coordinata x, oppure -1 se si è sul bordo. */
    private static int colonnaDa(double x) {
        int colonna = (int) Math.floor((x - BORDO - SPAZIO / 2) / PASSO);
        return (colonna >= 0 && colonna < Protocollo.COLONNE) ? colonna : -1;
    }

    private static double centroX(int colonna) {
        return BORDO + SPAZIO + RAGGIO + colonna * PASSO;
    }

    private static double centroY(int riga) {
        return FANTASMA + BORDO + SPAZIO + RAGGIO + riga * PASSO;
    }

    /** Mette, cambia o toglie la pedina in (riga, colonna) senza animazione. */
    private void mettiPedina(int riga, int colonna, char valore) {
        mostrate[riga][colonna] = valore;
        if (pedine[riga][colonna] != null) {
            strato.getChildren().remove(pedine[riga][colonna]);
            pedine[riga][colonna] = null;
        }
        if (valore != '.') {
            Circle pedina = new Circle(centroX(colonna), centroY(riga), RAGGIO);
            pedina.getStyleClass().add(classePedina(valore));
            pedine[riga][colonna] = pedina;
            strato.getChildren().add(pedina);
        }
    }

    /**
     * La pedina parte dalla fascia sopra la tavola (dove c'era il fantasma) e cade
     * fino alla sua casella con la "gravità" (sempre più veloce), poi fa due piccoli
     * rimbalzi. Passa dietro la faccia blu: si vede solo attraverso i buchi.
     */
    private void animaCaduta(int riga, int colonna) {
        Circle pedina = pedine[riga][colonna];
        double partenza = FANTASMA / 2 - centroY(riga);   // spostamento verso l'alto (negativo)
        double distanza = -partenza;

        TranslateTransition caduta = new TranslateTransition(
                Duration.millis(140 + 22 * Math.sqrt(distanza)), pedina);
        caduta.setFromY(partenza);
        caduta.setToY(0);
        caduta.setInterpolator(GRAVITA);

        SequentialTransition tutto = new SequentialTransition(
                caduta,
                salto(pedina, -9, 90), salto(pedina, 0, 90),   // primo rimbalzo
                salto(pedina, -3, 55), salto(pedina, 0, 55));  // secondo, più piccolo
        cadute++;
        tutto.setOnFinished(e -> {
            cadute--;
            if (cadute == 0 && ultimo != null) {
                aggiornaFine(ultimo);   // ora si può mostrare l'esito
            }
        });
        pedina.setTranslateY(partenza);   // subito in alto, prima del primo fotogramma
        tutto.play();
    }

    /**
     * Evidenzia le 4 pedine vincenti:
     *   1. una alla volta "saltano" verso lo schermo (si ingrandiscono) e tornano normali;
     *   2. una alla volta vengono contornate da un anello bianco e oro.
     * Le pedine vere stanno dietro la faccia blu: per farle uscire dai buchi
     * se ne mette una copia nello strato "sopra", davanti alla faccia.
     * Alla fine (e dopo una breve pausa) chiama allaFine: lì compare l'esito.
     */
    private void animaFila(int[][] fila, Runnable allaFine) {
        final double ritardo = 170;     // ms tra una pedina e la successiva
        final double salto = 360;       // durata del salto di una pedina (andata e ritorno)
        ParallelTransition tutto = new ParallelTransition();

        // 1. Salti, uno dopo l'altro
        for (int k = 0; k < 4; k++) {
            int r = fila[k][0], c = fila[k][1];
            if (r < 0 || r >= Protocollo.RIGHE || c < 0 || c >= Protocollo.COLONNE) {
                continue;
            }
            Circle copia = new Circle(centroX(c), centroY(r), RAGGIO);
            copia.getStyleClass().add(classePedina(mostrate[r][c]));
            copia.setEffect(new DropShadow(10, 0, 4, Color.rgb(10, 20, 60, 0.35)));
            sopra.getChildren().add(copia);

            ScaleTransition avanti = new ScaleTransition(Duration.millis(salto * 0.45), copia);
            avanti.setToX(1.3);
            avanti.setToY(1.3);
            avanti.setInterpolator(Interpolator.EASE_OUT);
            ScaleTransition indietro = new ScaleTransition(Duration.millis(salto * 0.55), copia);
            indietro.setToX(1.0);
            indietro.setToY(1.0);
            indietro.setInterpolator(Interpolator.EASE_IN);
            SequentialTransition rimbalzo = new SequentialTransition(avanti, indietro);
            rimbalzo.setDelay(Duration.millis(k * ritardo));
            tutto.getChildren().add(rimbalzo);
        }

        // 2. Anelli, uno dopo l'altro, quando i salti sono finiti
        double inizioAnelli = 3 * ritardo + salto + 80;
        for (int k = 0; k < 4; k++) {
            int r = fila[k][0], c = fila[k][1];
            if (r < 0 || r >= Protocollo.RIGHE || c < 0 || c >= Protocollo.COLONNE) {
                continue;
            }
            Circle bianco = new Circle(centroX(c), centroY(r), RAGGIO + 1.5);
            bianco.getStyleClass().add("partita-anello-bianco");
            Circle oro = new Circle(centroX(c), centroY(r), RAGGIO + 4);
            oro.getStyleClass().add("partita-anello-oro");
            Group anello = new Group(oro, bianco);
            anello.setOpacity(0);
            sopra.getChildren().add(anello);

            FadeTransition compare = new FadeTransition(Duration.millis(200), anello);
            compare.setToValue(1);
            ScaleTransition stringe = new ScaleTransition(Duration.millis(220), anello);
            stringe.setFromX(1.5);
            stringe.setFromY(1.5);
            stringe.setToX(1.0);
            stringe.setToY(1.0);
            stringe.setInterpolator(Interpolator.EASE_OUT);
            ParallelTransition entra = new ParallelTransition(compare, stringe);
            entra.setDelay(Duration.millis(inizioAnelli + k * ritardo));
            tutto.getChildren().add(entra);
        }

        // 3. Una piccola pausa per guardare la fila, poi l'esito
        SequentialTransition sequenza = new SequentialTransition(tutto, new PauseTransition(Duration.millis(550)));
        sequenza.setOnFinished(e -> allaFine.run());
        sequenza.play();
    }

    private static TranslateTransition salto(Node nodo, double y, double millis) {
        TranslateTransition t = new TranslateTransition(Duration.millis(millis), nodo);
        t.setToY(y);
        t.setInterpolator(y < 0 ? Interpolator.EASE_OUT : Interpolator.EASE_IN);
        return t;
    }

    // =====================================================================
    // Intestazione, banda del turno, piede
    // =====================================================================

    private Node intestazione(ModelloPartita modello, String mioNome) {
        Label sala = new Label("SALA DI GIOCO");
        sala.getStyleClass().add("partita-sopratitolo");
        Label titolo = new Label("Partita #" + modello.getId());
        titolo.getStyleClass().add("partita-titolo");
        VBox sinistra = new VBox(2, sala, titolo);
        sinistra.setMinWidth(150);

        // Le due schede dei giocatori: sempre il rosso a sinistra e il giallo a destra
        boolean ioRosso = mioColore == 'R';
        Node rosso = schedaGiocatore('R', ioRosso ? mioNome : avversario, ioRosso);
        Node giallo = schedaGiocatore('G', ioRosso ? avversario : mioNome, !ioRosso);
        Label vs = new Label("vs");
        vs.getStyleClass().add("partita-vs");
        HBox giocatori = new HBox(10, rosso, vs, giallo);
        giocatori.setAlignment(Pos.CENTER);
        HBox.setHgrow(giocatori, Priority.ALWAYS);

        pulsanteAbbandona.getStyleClass().add("partita-pulsante-contorno");
        HBox destra = new HBox(pulsanteAbbandona);
        destra.setAlignment(Pos.CENTER_RIGHT);
        destra.setMinWidth(150);

        HBox barra = new HBox(16, sinistra, giocatori, destra);
        barra.setAlignment(Pos.CENTER);
        barra.getStyleClass().add("partita-intestazione");
        return barra;
    }

    private static Node schedaGiocatore(char colore, String nome, boolean sonoIo) {
        Circle pedina = new Circle(11);
        pedina.getStyleClass().add(classePedina(colore));
        Label quale = new Label(colore == 'R' ? "ROSSO" : "GIALLO");
        quale.getStyleClass().add("partita-scheda-colore");
        Label chi = new Label(nome);
        chi.getStyleClass().add("partita-scheda-nome");
        HBox riga = new HBox(4, chi);
        riga.setAlignment(Pos.BASELINE_LEFT);
        if (sonoIo) {
            Label tu = new Label("(tu)");
            tu.getStyleClass().add("partita-scheda-tu");
            riga.getChildren().add(tu);
        }
        HBox scheda = new HBox(10, pedina, new VBox(1, quale, riga));
        scheda.setAlignment(Pos.CENTER_LEFT);
        scheda.getStyleClass().add("partita-scheda-giocatore");
        if (sonoIo) {
            scheda.getStyleClass().add("partita-scheda-mia");
        }
        return scheda;
    }

    private HBox bandaTurno() {
        sopraTurno.getStyleClass().add("partita-turno-sopra");
        titoloTurno.getStyleClass().add("partita-turno-titolo");
        destraTurno.getStyleClass().add("partita-turno-destra");
        Region spazio = new Region();
        HBox.setHgrow(spazio, Priority.ALWAYS);
        HBox banda = new HBox(12, pallinoTurno, new VBox(1, sopraTurno, titoloTurno), spazio, destraTurno);
        banda.setAlignment(Pos.CENTER_LEFT);
        banda.setMaxWidth(LARGHEZZA + 40);
        banda.getStyleClass().add("partita-turno");
        return banda;
    }

    private Node piede() {
        Circle connesso = new Circle(4);
        connesso.getStyleClass().add("lobby-pallino-verde");
        Label testo = new Label("Connesso alla partita");
        testo.getStyleClass().add("partita-piede-testo");
        Region spazio = new Region();
        HBox.setHgrow(spazio, Priority.ALWAYS);
        messaggio.getStyleClass().add("partita-messaggio");
        HBox piede = new HBox(8, connesso, testo, spazio, messaggio);
        piede.setAlignment(Pos.CENTER_LEFT);
        piede.getStyleClass().add("partita-piede");
        return piede;
    }

    // =====================================================================
    // Pannelli sopra la tavola
    // =====================================================================

    private HBox attesaRivincita() {
        ProgressIndicator rotella = new ProgressIndicator();   // gira all'infinito
        rotella.setPrefSize(13, 13);
        rotella.setMaxSize(13, 13);
        rotella.getStyleClass().add("lobby-rotella");
        Label testo = new Label("In attesa di " + avversario + "...");
        HBox box = new HBox(6, rotella, testo);
        box.setAlignment(Pos.CENTER);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        box.getStyleClass().add("partita-attesa");
        return box;
    }

    private VBox pannelloFine(Runnable alRitorno, Runnable allaRivincita) {
        iconaFine.setMinSize(56, 56);
        iconaFine.setMaxSize(56, 56);
        testoFine.getStyleClass().add("partita-fine-testo");
        testoFine.setWrapText(true);
        testoFine.setStyle("-fx-text-alignment: center;");

        pulsanteRivincita.getStyleClass().add("lobby-pulsante-principale");
        pulsanteRivincita.setOnAction(e -> allaRivincita.run());
        pulsanteTorna.getStyleClass().add("partita-pulsante-contorno");
        pulsanteTorna.setOnAction(e -> alRitorno.run());
        HBox pulsanti = new HBox(10, pulsanteRivincita, pulsanteTorna);
        pulsanti.setAlignment(Pos.CENTER);

        VBox pannello = new VBox(12, iconaFine, titoloFine, testoFine, attesaRivincita, pulsanti);
        VBox.setMargin(pulsanti, new Insets(6, 0, 0, 0));
        return pannello(pannello);
    }

    private VBox pannelloConferma(Runnable allAbbandono) {
        StackPane icona = new StackPane(icona("attenzione"));
        icona.getStyleClass().addAll("partita-icona", "partita-icona-sconfitta");
        icona.setMinSize(56, 56);
        icona.setMaxSize(56, 56);
        Label titolo = new Label("Abbandonare la partita?");
        titolo.getStyleClass().addAll("partita-fine-titolo", "partita-conferma-titolo");
        Label testo = new Label("Se abbandoni, la vittoria va a " + avversario + ".");
        testo.getStyleClass().add("partita-fine-testo");

        Button continua = new Button("Continua a giocare");
        continua.getStyleClass().add("partita-pulsante-contorno");
        continua.setOnAction(e -> chiudiVelo());
        Button abbandona = new Button("Abbandona");
        abbandona.getStyleClass().add("partita-pulsante-pericolo");
        abbandona.setOnAction(e -> {
            chiudiVelo();
            allAbbandono.run();
        });
        HBox pulsanti = new HBox(10, continua, abbandona);
        pulsanti.setAlignment(Pos.CENTER);

        VBox pannello = new VBox(12, icona, titolo, testo, pulsanti);
        VBox.setMargin(pulsanti, new Insets(6, 0, 0, 0));
        return pannello(pannello);
    }

    private static VBox pannello(VBox contenuto) {
        contenuto.setAlignment(Pos.CENTER);
        contenuto.getStyleClass().add("partita-pannello");
        contenuto.setMaxSize(380, Region.USE_PREF_SIZE);
        contenuto.setPrefWidth(380);
        return contenuto;
    }

    private void apriConferma() {
        if (ultimo != null && !ultimo.isFinita()) {
            apriVelo(pannelloConferma);
        }
    }

    /** Mostra un pannello sopra la tavola, che si sfoca e si scurisce. */
    private void apriVelo(VBox pannello) {
        mostra(pannelloFine, pannello == pannelloFine);
        mostra(pannelloConferma, pannello == pannelloConferma);
        mostra(velo, true);
        contenutoCentro.setEffect(new GaussianBlur(6));
        fantasma.setVisible(false);
    }

    private void chiudiVelo() {
        mostra(velo, false);
        contenutoCentro.setEffect(null);
    }

    // =====================================================================
    // Piccoli aiuti
    // =====================================================================

    /** Le icone dei pannelli, disegnate con linee (SVGPath). */
    private static Node icona(String tipo) {
        SVGPath segno = new SVGPath();
        switch (tipo) {
            case "vittoria"  -> segno.setContent("M5 12.5 L10 17.5 L19 7.5");
            case "sconfitta" -> segno.setContent("M7 7 L17 17 M17 7 L7 17");
            case "attenzione" -> segno.setContent("M12 5 L12 14 M12 18 L12 18.5");
            default          -> segno.setContent("M6 12 L18 12");
        }
        segno.getStyleClass().add("partita-icona-segno");
        return segno;
    }

    private static void mostra(Node elemento, boolean visibile) {
        elemento.setVisible(visibile);
        elemento.setManaged(visibile);
    }

    private static char altroColore(char colore) {
        return colore == 'R' ? 'G' : 'R';
    }

    private static String classePedina(char casella) {
        return casella == 'R' ? "partita-pedina-rossa" : "partita-pedina-gialla";
    }
}
