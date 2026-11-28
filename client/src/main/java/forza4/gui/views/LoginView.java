package forza4.gui.views;

import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

/**
 * Schermata di login: solo grafica.
 * Quando si preme "Entra" passa il nome a chi l'ha creata (LoginController),
 * che decide cosa fare. Non sa niente del server né del protocollo.
 *
 * Tre stati (vedi i metodi pubblici):
 *   normale    -> campo e pulsante attivi
 *   in attesa  -> rotella "Accesso in corso...", campo e pulsante disattivati
 *   errore     -> riquadro rosso con il messaggio e bordo rosso sul campo
 * Lo stile è in stile.css, classi che iniziano con "login-".
 */
public final class LoginView {

    private final StackPane radice;
    private final TextField campoNome = new TextField();
    private final Button pulsanteEntra = new Button("Entra");

    // Riquadro "Accesso in corso..." con la rotella che gira
    private final HBox riquadroAttesa;
    // Riquadro rosso con il messaggio di errore
    private final HBox riquadroErrore;
    private final Label testoErrore = new Label();

    /** allEntra: cosa fare quando l'utente preme "Entra" (riceve il nome scritto). */
    public LoginView(Consumer<String> allEntra) {
        // --- Logo e titoli ---
        Label forza = new Label("Forza ");
        forza.getStyleClass().add("login-titolo");
        Label quattro = new Label("4");
        quattro.getStyleClass().addAll("login-titolo", "login-titolo-numero");
        HBox titolo = new HBox(0, forza, quattro);
        titolo.setAlignment(Pos.CENTER);

        Label domanda = new Label("Pronto a giocare?");
        domanda.getStyleClass().add("login-domanda");

        Label sottotitolo = new Label("Allinea quattro pedine prima del tuo avversario");
        sottotitolo.getStyleClass().add("login-sottotitolo");
        sottotitolo.setWrapText(true);
        sottotitolo.setMaxWidth(240);
        sottotitolo.setStyle("-fx-text-alignment: center;");

        VBox intestazione = new VBox(6, logo(), titolo, domanda, sottotitolo);
        intestazione.setAlignment(Pos.CENTER);

        // --- Campo del nome ---
        Label etichettaNome = new Label("Il tuo nome");
        etichettaNome.getStyleClass().add("login-etichetta");

        campoNome.setPromptText("Es. mario");   // testo grigio mostrato quando il campo è vuoto
        campoNome.getStyleClass().add("login-campo");
        campoNome.setMaxWidth(Double.MAX_VALUE);
        // Appena l'utente ricomincia a scrivere, l'errore sparisce
        campoNome.textProperty().addListener((oss, prima, dopo) -> mostraErrore(""));
        Label aiuto = new Label("1–16 caratteri: lettere, cifre e _");
        aiuto.getStyleClass().add("login-aiuto");

        // --- Riquadro di attesa: rotella + testo ---
        ProgressIndicator rotella = new ProgressIndicator();   // senza valore = gira all'infinito
        rotella.getStyleClass().add("login-rotella");
        rotella.setPrefSize(16, 16);
        rotella.setMaxSize(16, 16);
        Label testoAttesa = new Label("Accesso in corso...");
        riquadroAttesa = new HBox(8, rotella, testoAttesa);
        riquadroAttesa.setAlignment(Pos.CENTER_LEFT);
        riquadroAttesa.getStyleClass().add("login-riquadro-attesa");

        // --- Riquadro di errore: pallino rosso + testo ---
        Circle pallino = new Circle(3.5);
        pallino.getStyleClass().add("login-pallino-errore");
        testoErrore.setWrapText(true);
        riquadroErrore = new HBox(8, pallino, testoErrore);
        riquadroErrore.setAlignment(Pos.CENTER_LEFT);
        riquadroErrore.getStyleClass().add("login-riquadro-errore");

        // --- Pulsante ---
        pulsanteEntra.getStyleClass().add("login-pulsante");
        pulsanteEntra.setDefaultButton(true);      // il tasto Invio equivale al clic
        pulsanteEntra.setMaxWidth(Double.MAX_VALUE);
        // trim() toglie gli spazi ai lati del nome
        pulsanteEntra.setOnAction(e -> allEntra.accept(campoNome.getText().trim()));

        Label nota = new Label("Nessuna registrazione necessaria");
        nota.getStyleClass().add("login-nota");

        VBox modulo = new VBox(6, etichettaNome, campoNome, aiuto);
        VBox scheda = new VBox(16, intestazione, modulo, riquadroAttesa, riquadroErrore, pulsanteEntra, nota);
        scheda.setAlignment(Pos.CENTER);
        scheda.getStyleClass().add("login-scheda");
        scheda.setMaxWidth(420);
        scheda.setMaxHeight(VBox.USE_PREF_SIZE);

        // --- Sfondo chiaro con due cerchi decorativi negli angoli ---
        // setManaged(false): lo StackPane non li sposta, la loro posizione la decidiamo noi
        // (per un cerchio, layoutX/layoutY sono le coordinate del centro)
        Circle cerchioGiallo = new Circle(95);
        cerchioGiallo.getStyleClass().add("login-cerchio-giallo");
        cerchioGiallo.setManaged(false);
        cerchioGiallo.setLayoutX(20);            // angolo in alto a sinistra, quasi tutto fuori
        cerchioGiallo.setLayoutY(20);
        Circle cerchioViola = new Circle(75);
        cerchioViola.getStyleClass().add("login-cerchio-viola");
        cerchioViola.setManaged(false);

        radice = new StackPane(cerchioGiallo, cerchioViola, scheda);
        radice.getStyleClass().add("login-sfondo");
        // Il cerchio viola resta nell'angolo in basso a destra anche quando la finestra cambia misura
        cerchioViola.layoutXProperty().bind(radice.widthProperty().subtract(10));
        cerchioViola.layoutYProperty().bind(radice.heightProperty().subtract(10));

        mostraErrore("");
        setInAttesa(false);
    }

    public Parent getRadice() {
        return radice;
    }

    /** Mostra un messaggio di errore (vuoto = nessun errore). */
    public void mostraErrore(String testo) {
        boolean ciE = testo != null && !testo.isEmpty();
        testoErrore.setText(ciE ? testo : "");
        mostra(riquadroErrore, ciE);
        // Bordo rosso sul campo quando c'è un errore
        if (ciE) {
            if (!campoNome.getStyleClass().contains("login-campo-errore")) {
                campoNome.getStyleClass().add("login-campo-errore");
            }
        } else {
            campoNome.getStyleClass().remove("login-campo-errore");
        }
    }

    /** Blocca o sblocca il modulo mentre si aspetta il server (con la rotella). */
    public void setInAttesa(boolean attesa) {
        campoNome.setDisable(attesa);
        pulsanteEntra.setDisable(attesa);
        pulsanteEntra.setText(attesa ? "Attendi..." : "Entra");
        mostra(riquadroAttesa, attesa);
    }

    /** Mostra o nasconde un elemento; quando è nascosto non occupa spazio. */
    private static void mostra(HBox elemento, boolean visibile) {
        elemento.setVisible(visibile);
        elemento.setManaged(visibile);
    }

    /** Il logo: un riquadro blu inclinato con quattro pedine, rosse e gialle a scacchiera. */
    private static StackPane logo() {
        GridPane pedine = new GridPane();
        pedine.setHgap(9);
        pedine.setVgap(9);
        pedine.setAlignment(Pos.CENTER);
        pedine.add(pedina("rossa"), 0, 0);
        pedine.add(pedina("gialla"), 1, 0);
        pedine.add(pedina("gialla"), 0, 1);
        pedine.add(pedina("rossa"), 1, 1);

        StackPane riquadro = new StackPane(pedine);
        riquadro.getStyleClass().add("login-logo");
        riquadro.setPrefSize(78, 60);
        riquadro.setMaxSize(78, 60);
        riquadro.setRotate(-4);
        return riquadro;
    }

    private static Circle pedina(String colore) {
        Circle cerchio = new Circle(9);
        cerchio.getStyleClass().addAll("login-pedina", colore);
        return cerchio;
    }
}
