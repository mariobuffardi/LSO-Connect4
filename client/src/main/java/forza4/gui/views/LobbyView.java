package forza4.gui.views;

import forza4.model.ModelloLobby;
import forza4.model.PartitaInfo;
import forza4.model.Richiesta;
import java.util.ArrayList;
import java.util.List;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

/**
 * Lobby: solo grafica. Mostra i dati del ModelloLobby (partite, la mia richiesta,
 * le richieste per le mie partite) e, quando l'utente preme un pulsante, avvisa
 * il LobbyController tramite l'interfaccia Azioni. Non sa niente del server.
 *
 * Disposizione:
 *   in alto     intestazione: logo, giocatore (pallino verde lampeggiante), "Crea partita"
 *   a sinistra  elenco delle partite, con "Unisciti" sulle righe
 *   a destra    "La mia richiesta" (rotella che gira finché si aspetta)
 *               e "Richieste per le tue partite" (Accetta / Rifiuta)
 *   in basso    barra dei messaggi (INFO / ERRORE)
 * Lo stile è in stile.css, classi che iniziano con "lobby-".
 */
public final class LobbyView {

    /** Cosa può chiedere l'utente dalla lobby: lo implementa il LobbyController. */
    public interface Azioni {
        void creaPartita();
        void aggiorna();
        void unisciti(PartitaInfo partita);
        void accetta(Richiesta richiesta);
        void rifiuta(Richiesta richiesta);
        void annullaRichiesta();
        void elimina(PartitaInfo partita);
    }

    private final BorderPane radice = new BorderPane();
    private final Label etichettaMessaggio = new Label("INFO");
    private final Label testoMessaggio = new Label();

    /* Le animazioni (pallini che lampeggiano): si fermano quando la lobby
       non è più mostrata, così non restano attive in sottofondo */
    private final List<Animation> animazioni = new ArrayList<>();

    public LobbyView(String mioNome, ModelloLobby modello, Azioni azioni) {
        radice.getStyleClass().add("lobby-sfondo");
        radice.setTop(intestazione(mioNome, azioni));
        radice.setBottom(barraMessaggi());

        VBox colonnaDestra = new VBox(14, schedaMiaRichiesta(modello, azioni), schedaNotifiche(modello, azioni));
        colonnaDestra.setPrefWidth(270);
        colonnaDestra.setMinWidth(230);
        VBox.setVgrow(colonnaDestra.getChildren().get(1), Priority.ALWAYS);

        Node partite = schedaPartite(mioNome, modello, azioni);
        HBox.setHgrow(partite, Priority.ALWAYS);
        HBox corpo = new HBox(14, partite, colonnaDestra);
        corpo.getStyleClass().add("lobby-corpo");
        radice.setCenter(corpo);

        // Quando si cambia schermata la lobby esce dalla scena: le animazioni si fermano
        radice.sceneProperty().addListener((oss, prima, dopo) -> {
            if (dopo == null) {
                animazioni.forEach(Animation::stop);
            }
        });
    }

    public Parent getRadice() {
        return radice;
    }

    /** Messaggio informativo nella barra in basso. */
    public void mostraInfo(String testo) {
        etichettaMessaggio.setText("INFO");
        etichettaMessaggio.getStyleClass().setAll("label", "lobby-etichetta-info");
        testoMessaggio.setText(testo);
    }

    /** Messaggio di errore nella barra in basso. */
    public void mostraErrore(String testo) {
        etichettaMessaggio.setText("ERRORE");
        etichettaMessaggio.getStyleClass().setAll("label", "lobby-etichetta-errore");
        testoMessaggio.setText(testo);
    }

    // =====================================================================
    // Intestazione e barra dei messaggi
    // =====================================================================

    private Node intestazione(String mioNome, Azioni azioni) {
        Label forza = new Label("Forza ");
        forza.getStyleClass().add("lobby-logo-testo");
        Label quattro = new Label("4");
        quattro.getStyleClass().addAll("lobby-logo-testo", "lobby-logo-numero");
        HBox marchio = new HBox(10, logo(), new HBox(0, forza, quattro));
        marchio.setAlignment(Pos.CENTER_LEFT);

        Circle online = new Circle(4.5);
        online.getStyleClass().add("lobby-pallino-verde");
        lampeggia(online).play();
        Label etichetta = new Label("Giocatore:");
        etichetta.getStyleClass().add("lobby-giocatore");
        Label nome = new Label(mioNome);
        nome.getStyleClass().addAll("lobby-giocatore", "lobby-grassetto");
        HBox giocatore = new HBox(6, online, etichetta, nome);
        giocatore.setAlignment(Pos.CENTER_LEFT);

        Button crea = new Button("Crea partita");
        crea.getStyleClass().add("lobby-pulsante-principale");
        crea.setOnAction(e -> azioni.creaPartita());

        HBox barra = new HBox(20, marchio, spazio(), giocatore, crea);
        barra.setAlignment(Pos.CENTER_LEFT);
        barra.getStyleClass().add("lobby-intestazione");
        return barra;
    }

    private Node barraMessaggi() {
        etichettaMessaggio.getStyleClass().add("lobby-etichetta-info");
        testoMessaggio.getStyleClass().add("lobby-testo-messaggio");
        HBox barra = new HBox(10, etichettaMessaggio, testoMessaggio);
        barra.setAlignment(Pos.CENTER_LEFT);
        barra.getStyleClass().add("lobby-barra-messaggi");
        return barra;
    }

    // =====================================================================
    // Scheda a sinistra: le partite
    // =====================================================================

    private Node schedaPartite(String mioNome, ModelloLobby modello, Azioni azioni) {
        Label sopratitolo = new Label("LOBBY ONLINE");
        sopratitolo.getStyleClass().add("lobby-sopratitolo");
        Label titolo = new Label("Partite disponibili");
        titolo.getStyleClass().add("lobby-titolo");
        Button aggiorna = new Button("↻  Aggiorna");
        aggiorna.getStyleClass().add("lobby-pulsante-chiaro");
        aggiorna.setOnAction(e -> azioni.aggiorna());
        HBox testa = new HBox(new VBox(2, sopratitolo, titolo), spazio(), aggiorna);
        testa.setAlignment(Pos.TOP_LEFT);

        // Intestazione delle colonne (stesse larghezze delle righe, vedi CellaPartita)
        HBox colonne = new HBox(0,
                larga(intestazioneColonna("PARTITA"), 70),
                cresce(intestazioneColonna("CREATORE")),
                larga(intestazioneColonna("STATO"), 110),
                larga(new Label(), 100));
        colonne.getStyleClass().add("lobby-colonne");

        ListView<PartitaInfo> lista = new ListView<>(modello.getPartite());
        lista.getStyleClass().add("lobby-lista-partite");
        lista.setCellFactory(v -> new CellaPartita(mioNome, modello, azioni));
        VBox.setVgrow(lista, Priority.ALWAYS);

        // "Unisciti" dipende dalla mia richiesta: quando cambia, le righe si ridisegnano
        modello.miaRichiestaProperty().addListener((oss, prima, dopo) -> lista.refresh());

        Label avviso = new Label("Annulla la richiesta attuale per chiederne un'altra.");
        avviso.getStyleClass().add("lobby-avviso");
        avviso.setMaxWidth(Double.MAX_VALUE);
        Runnable aggiornaAvviso = () -> mostra(avviso, modello.getMiaRichiesta() != null);
        aggiornaAvviso.run();
        modello.miaRichiestaProperty().addListener((oss, prima, dopo) -> aggiornaAvviso.run());

        VBox elenco = new VBox(8, colonne, lista, avviso);
        VBox.setVgrow(elenco, Priority.ALWAYS);

        // Elenco vuoto: disegno della griglia e invito a creare una partita
        Node vuoto = statoVuotoPartite(azioni);
        Runnable scegli = () -> {
            boolean ciSono = !modello.getPartite().isEmpty();
            mostra(elenco, ciSono);
            mostra(vuoto, !ciSono);
        };
        scegli.run();
        modello.getPartite().addListener((ListChangeListener<PartitaInfo>) c -> scegli.run());

        VBox scheda = new VBox(16, testa, elenco, vuoto);
        scheda.getStyleClass().add("lobby-scheda");
        return scheda;
    }

    private Node statoVuotoPartite(Azioni azioni) {
        GridPane fori = new GridPane();
        fori.setHgap(6);
        fori.setVgap(6);
        fori.setAlignment(Pos.CENTER);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 4; c++) {
                Circle foro = new Circle(7);
                foro.getStyleClass().add("lobby-vuoto-foro");
                fori.add(foro, c, r);
            }
        }
        StackPane griglia = new StackPane(fori);
        griglia.getStyleClass().add("lobby-vuoto-griglia");
        griglia.setMaxSize(96, 70);
        griglia.setRotate(-4);

        Label titolo = new Label("Qui c'è ancora spazio");
        titolo.getStyleClass().add("lobby-vuoto-titolo");
        Label testo = new Label("Nessuna partita disponibile: creane una!");
        testo.getStyleClass().add("lobby-testo-grigio");
        Button crea = new Button("Crea la prima partita");
        crea.getStyleClass().add("lobby-pulsante-principale");
        crea.setOnAction(e -> azioni.creaPartita());

        VBox box = new VBox(10, griglia, titolo, testo, crea);
        box.setAlignment(Pos.CENTER);
        VBox.setMargin(crea, new javafx.geometry.Insets(6, 0, 0, 0));
        VBox.setVgrow(box, Priority.ALWAYS);
        return box;
    }

    /** Una riga dell'elenco: #ID, "creata da ...", stato e, se serve, "Unisciti" o "Elimina". */
    private static final class CellaPartita extends ListCell<PartitaInfo> {
        private final String mioNome;
        private final ModelloLobby modello;
        private final Azioni azioni;

        CellaPartita(String mioNome, ModelloLobby modello, Azioni azioni) {
            this.mioNome = mioNome;
            this.modello = modello;
            this.azioni = azioni;
        }

        @Override
        protected void updateItem(PartitaInfo partita, boolean vuota) {
            super.updateItem(partita, vuota);
            setText(null);
            if (vuota || partita == null) {
                setGraphic(null);
                return;
            }
            Label id = new Label("#" + partita.id());
            id.getStyleClass().add("lobby-id-partita");

            boolean mia = partita.creatore().equals(mioNome);
            Label creataDa = new Label("creata da ");
            creataDa.getStyleClass().add("lobby-testo-grigio");
            Label creatore = new Label(mia ? "te" : partita.creatore());
            creatore.getStyleClass().add("lobby-grassetto");
            HBox chi = new HBox(0, creataDa, creatore);
            chi.setAlignment(Pos.CENTER_LEFT);

            Label stato = new Label(statoLeggibile(partita.stato()));
            stato.getStyleClass().addAll("lobby-stato", classeStato(partita.stato()));
            HBox contenitoreStato = new HBox(stato);
            contenitoreStato.setAlignment(Pos.CENTER_LEFT);

            // "Unisciti": solo sulle partite in attesa degli altri;
            // disattivato se ho già una richiesta in attesa (una alla volta).
            // "Elimina": solo sulle mie partite in attesa.
            Node azione = new Label();
            if (partita.stato().equals("IN_ATTESA") && mia) {
                Button elimina = new Button("Elimina");
                elimina.getStyleClass().add("lobby-pulsante-elimina");
                elimina.setOnAction(e -> azioni.elimina(partita));
                azione = elimina;
            } else if (partita.stato().equals("IN_ATTESA")) {
                Button unisciti = new Button("Unisciti");
                unisciti.getStyleClass().add("lobby-pulsante-unisciti");
                unisciti.setDisable(modello.getMiaRichiesta() != null);
                unisciti.setOnAction(e -> azioni.unisciti(partita));
                azione = unisciti;
            }
            HBox contenitoreAzione = new HBox(azione);
            contenitoreAzione.setAlignment(Pos.CENTER_RIGHT);

            HBox riga = new HBox(0, larga(id, 70), cresce(chi), larga(contenitoreStato, 110),
                    larga(contenitoreAzione, 100));
            riga.setAlignment(Pos.CENTER_LEFT);
            riga.getStyleClass().add("lobby-riga");
            setGraphic(riga);
        }
    }

    // =====================================================================
    // Scheda a destra in alto: la mia richiesta
    // =====================================================================

    private Node schedaMiaRichiesta(ModelloLobby modello, Azioni azioni) {
        Label titolo = new Label("La mia richiesta");
        titolo.getStyleClass().add("lobby-titolo-scheda");
        Circle pallino = new Circle(4.5);
        FadeTransition lampeggio = lampeggia(pallino);
        HBox testa = new HBox(titolo, spazio(), pallino);
        testa.setAlignment(Pos.CENTER_LEFT);

        // Con una richiesta: "Partita #3 di marta", rotella, "Annulla richiesta"
        Label partita = new Label("Partita ");
        Label numero = new Label();
        numero.getStyleClass().add("lobby-grassetto");
        Label di = new Label(" di ");
        Label creatore = new Label();
        creatore.getStyleClass().add("lobby-grassetto");
        HBox descrizione = new HBox(0, partita, numero, di, creatore);
        descrizione.getStyleClass().add("lobby-richiesta-testo");

        ProgressIndicator rotella = new ProgressIndicator();   // senza valore: gira all'infinito
        rotella.getStyleClass().add("lobby-rotella");
        rotella.setPrefSize(14, 14);
        rotella.setMaxSize(14, 14);
        Label attesa = new Label("In attesa di risposta");
        attesa.getStyleClass().add("lobby-testo-piccolo");
        HBox inAttesa = new HBox(6, rotella, attesa);
        inAttesa.setAlignment(Pos.CENTER_LEFT);

        Button annulla = new Button("Annulla richiesta");
        annulla.getStyleClass().add("lobby-pulsante-contorno");
        annulla.setMaxWidth(Double.MAX_VALUE);
        annulla.setOnAction(e -> azioni.annullaRichiesta());

        VBox conRichiesta = new VBox(8, descrizione, inAttesa, annulla);
        VBox.setMargin(annulla, new javafx.geometry.Insets(4, 0, 0, 0));

        // Senza richiesta
        Label nessuna = new Label("Nessuna richiesta inviata");
        nessuna.getStyleClass().add("lobby-testo-piccolo");
        StackPane senzaRichiesta = new StackPane(nessuna);
        senzaRichiesta.setMinHeight(70);

        Runnable aggiorna = () -> {
            PartitaInfo r = modello.getMiaRichiesta();
            boolean ciE = r != null;
            mostra(conRichiesta, ciE);
            mostra(senzaRichiesta, !ciE);
            rotella.setVisible(ciE);   // la rotella gira solo mentre si aspetta
            if (ciE) {
                numero.setText("#" + r.id());
                creatore.setText(r.creatore());
                pallino.getStyleClass().setAll("lobby-pallino-giallo");
                lampeggio.play();
            } else {
                lampeggio.stop();
                pallino.setOpacity(1);
                pallino.getStyleClass().setAll("lobby-pallino-spento");
            }
        };
        aggiorna.run();
        modello.miaRichiestaProperty().addListener((oss, prima, dopo) -> aggiorna.run());

        VBox scheda = new VBox(12, testa, conRichiesta, senzaRichiesta);
        scheda.getStyleClass().add("lobby-scheda");
        return scheda;
    }

    // =====================================================================
    // Scheda a destra in basso: richieste per le mie partite
    // =====================================================================

    private Node schedaNotifiche(ModelloLobby modello, Azioni azioni) {
        Label titolo = new Label("Richieste per le tue partite");
        titolo.getStyleClass().add("lobby-titolo-scheda");
        Label contatore = new Label();
        HBox testa = new HBox(titolo, spazio(), contatore);
        testa.setAlignment(Pos.CENTER_LEFT);

        ListView<Richiesta> lista = new ListView<>(modello.getRichieste());
        lista.getStyleClass().add("lobby-lista-richieste");
        lista.setCellFactory(v -> new CellaRichiesta(azioni));
        VBox.setVgrow(lista, Priority.ALWAYS);

        // Nessuna richiesta: campanella e testo
        SVGPath campanella = new SVGPath();
        campanella.setContent("M12 3 C8.7 3 6 5.7 6 9 L6 14 L4 16.5 L4 17.5 L20 17.5 L20 16.5 L18 14 L18 9 "
                + "C18 5.7 15.3 3 12 3 Z M9.8 19.5 C10.2 20.6 11 21.2 12 21.2 C13 21.2 13.8 20.6 14.2 19.5 Z");
        campanella.getStyleClass().add("lobby-campanella");
        Label nessuna = new Label("Nessuna richiesta per ora");
        nessuna.getStyleClass().add("lobby-testo-piccolo");
        VBox vuoto = new VBox(8, campanella, nessuna);
        vuoto.setAlignment(Pos.CENTER);
        VBox.setVgrow(vuoto, Priority.ALWAYS);

        Runnable aggiorna = () -> {
            int quante = modello.getRichieste().size();
            contatore.setText(String.valueOf(quante));
            contatore.getStyleClass().setAll("label", quante > 0 ? "lobby-badge-rosso" : "lobby-badge-grigio");
            mostra(lista, quante > 0);
            mostra(vuoto, quante == 0);
        };
        aggiorna.run();
        modello.getRichieste().addListener((ListChangeListener<Richiesta>) c -> aggiorna.run());

        VBox scheda = new VBox(12, testa, lista, vuoto);
        scheda.getStyleClass().add("lobby-scheda");
        return scheda;
    }

    /** Una richiesta: iniziale del nome, "bob vuole giocare", "Partita #1", Accetta / Rifiuta. */
    private static final class CellaRichiesta extends ListCell<Richiesta> {
        private final Azioni azioni;

        CellaRichiesta(Azioni azioni) {
            this.azioni = azioni;
        }

        @Override
        protected void updateItem(Richiesta richiesta, boolean vuota) {
            super.updateItem(richiesta, vuota);
            setText(null);
            if (vuota || richiesta == null) {
                setGraphic(null);
                return;
            }
            Label iniziale = new Label(richiesta.nome().substring(0, 1).toUpperCase());
            iniziale.getStyleClass().add("lobby-avatar");
            iniziale.setMinSize(30, 30);
            iniziale.setPrefSize(30, 30);
            iniziale.setAlignment(Pos.CENTER);

            Label nome = new Label(richiesta.nome());
            nome.getStyleClass().addAll("lobby-testo-piccolo-scuro", "lobby-grassetto");
            Label vuole = new Label(" vuole giocare");
            vuole.getStyleClass().add("lobby-testo-piccolo-scuro");
            Label partita = new Label("Partita #" + richiesta.idPartita());
            partita.getStyleClass().add("lobby-testo-mini");

            Button accetta = new Button("Accetta");
            accetta.getStyleClass().add("lobby-pulsante-accetta");
            accetta.setOnAction(e -> azioni.accetta(richiesta));
            Button rifiuta = new Button("Rifiuta");
            rifiuta.getStyleClass().add("lobby-pulsante-rifiuta");
            rifiuta.setOnAction(e -> azioni.rifiuta(richiesta));

            VBox testo = new VBox(2, new HBox(0, nome, vuole), partita, new HBox(6, accetta, rifiuta));
            VBox.setMargin(testo.getChildren().get(2), new javafx.geometry.Insets(6, 0, 0, 0));
            HBox riga = new HBox(10, iniziale, testo);
            riga.getStyleClass().add("lobby-riga-richiesta");
            setGraphic(riga);
        }
    }

    // =====================================================================
    // Piccoli aiuti
    // =====================================================================

    /** Il logo piccolo: riquadro blu con quattro pedine. */
    private static Node logo() {
        GridPane pedine = new GridPane();
        pedine.setHgap(5);
        pedine.setVgap(5);
        pedine.setAlignment(Pos.CENTER);
        String[] colori = {"rossa", "gialla", "gialla", "rossa"};
        for (int k = 0; k < 4; k++) {
            Circle c = new Circle(5);
            c.getStyleClass().addAll("login-pedina", colori[k]);
            pedine.add(c, k % 2, k / 2);
        }
        StackPane riquadro = new StackPane(pedine);
        riquadro.getStyleClass().add("login-logo");
        riquadro.setPrefSize(42, 34);
        riquadro.setMaxSize(42, 34);
        return riquadro;
    }

    /** Fa lampeggiare dolcemente un elemento (opacità da 1 a 0,3 e ritorno, all'infinito). */
    private FadeTransition lampeggia(Node nodo) {
        FadeTransition f = new FadeTransition(Duration.millis(1100), nodo);
        f.setFromValue(1.0);
        f.setToValue(0.3);
        f.setAutoReverse(true);
        f.setCycleCount(Animation.INDEFINITE);
        animazioni.add(f);
        return f;
    }

    private static Label intestazioneColonna(String testo) {
        Label l = new Label(testo);
        l.getStyleClass().add("lobby-intestazione-colonna");
        return l;
    }

    /** Uno spazio vuoto che si allarga: spinge a destra gli elementi successivi. */
    private static Region spazio() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    /** Dà una larghezza fissa a un elemento (le colonne della tabella). */
    private static Node larga(Region elemento, double larghezza) {
        elemento.setMinWidth(larghezza);
        elemento.setPrefWidth(larghezza);
        elemento.setMaxWidth(larghezza);
        return elemento;
    }

    /** L'elemento occupa tutto lo spazio rimasto nella riga. */
    private static Node cresce(Region elemento) {
        elemento.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(elemento, Priority.ALWAYS);
        return elemento;
    }

    /** Mostra o nasconde un elemento; quando è nascosto non occupa spazio. */
    private static void mostra(Node elemento, boolean visibile) {
        elemento.setVisible(visibile);
        elemento.setManaged(visibile);
    }

    private static String statoLeggibile(String stato) {
        switch (stato) {
            case "IN_ATTESA": return "In attesa";
            case "IN_CORSO":  return "In corso";
            case "TERMINATA": return "Terminata";
            default:          return stato;
        }
    }

    private static String classeStato(String stato) {
        switch (stato) {
            case "IN_ATTESA": return "lobby-stato-attesa";
            case "IN_CORSO":  return "lobby-stato-corso";
            default:          return "lobby-stato-terminata";
        }
    }
}
