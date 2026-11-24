package forza4.gui.views;

import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

/**
 * Schermata di login: solo grafica.
 * Quando si preme "Entra" passa il nome a chi l'ha creata (LoginController),
 * che decide cosa fare. Non sa niente del server né del protocollo.
 */
public class LoginView {

    private final StackPane radice;
    private final TextField campoNome = new TextField();
    private final Button pulsanteEntra = new Button("Entra");
    private final Label etichettaErrore = new Label();
    private final Label etichettaInfo = new Label();

    /** allEntra: cosa fare quando l'utente preme "Entra" (riceve il nome scritto). */
    public LoginView(Consumer<String> allEntra) {
        // --- Gli elementi della schermata ---
        HBox pedine = new HBox(8, pedina("rossa"), pedina("gialla"), pedina("rossa"), pedina("gialla"));
        pedine.setAlignment(Pos.CENTER);

        Label titolo = new Label("Forza 4");
        titolo.getStyleClass().add("titolo");

        Label sottotitolo = new Label("Allinea quattro pedine prima del tuo avversario");
        sottotitolo.getStyleClass().add("sottotitolo");

        campoNome.setPromptText("Il tuo nome");   // testo grigio mostrato quando il campo è vuoto
        campoNome.setMaxWidth(260);

        pulsanteEntra.getStyleClass().add("primario");
        pulsanteEntra.setDefaultButton(true);      // il tasto Invio equivale al clic
        pulsanteEntra.setMaxWidth(260);
        // trim() toglie gli spazi ai lati del nome
        pulsanteEntra.setOnAction(e -> allEntra.accept(campoNome.getText().trim()));

        etichettaErrore.getStyleClass().add("errore");
        etichettaInfo.getStyleClass().add("info");

        // --- La scheda bianca al centro, su uno sfondo colorato ---
        VBox scheda = new VBox(14, pedine, titolo, sottotitolo, campoNome, pulsanteEntra,
                etichettaInfo, etichettaErrore);
        scheda.setAlignment(Pos.CENTER);
        scheda.getStyleClass().add("scheda");
        scheda.setMaxWidth(420);
        scheda.setMaxHeight(VBox.USE_PREF_SIZE);

        radice = new StackPane(scheda);
        radice.getStyleClass().add("sfondo");
    }

    public Parent getRadice() {
        return radice;
    }

    /** Mostra un messaggio di errore (vuoto = nessun errore). */
    public void mostraErrore(String testo) {
        etichettaErrore.setText(testo);
    }

    /** Blocca o sblocca il modulo mentre si aspetta il server. */
    public void setInAttesa(boolean attesa) {
        campoNome.setDisable(attesa);
        pulsanteEntra.setDisable(attesa);
        etichettaInfo.setText(attesa ? "Accesso in corso..." : "");
    }

    /** Una pedina decorativa (cerchio rosso o giallo). */
    private static Circle pedina(String colore) {
        Circle cerchio = new Circle(11);
        cerchio.getStyleClass().addAll("pedina", colore);
        return cerchio;
    }
}
