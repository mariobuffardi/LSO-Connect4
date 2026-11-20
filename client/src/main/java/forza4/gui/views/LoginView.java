package forza4.gui.views;

import forza4.gui.Navigatore;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/**
 * Schermata di login: il giocatore sceglie il nome.
 * Per ora non c'è la rete: premendo "Entra" il nome viene solo stampato in console.
 */
public class LoginView {

    /** Costruisce la schermata e la restituisce, pronta da mostrare. */
    public static Parent crea(Navigatore navigatore) {
        // --- Gli elementi della schermata ---
        Label titolo = new Label("Forza 4");
        titolo.setStyle("-fx-font-size: 28px; -fx-font-weight: bold;");

        TextField campoNome = new TextField();
        campoNome.setPromptText("Il tuo nome");   // testo grigio mostrato quando il campo è vuoto
        campoNome.setMaxWidth(250);

        Button pulsanteEntra = new Button("Entra");

        // Scritta per gli errori (all'inizio vuota)
        Label etichettaErrore = new Label();
        etichettaErrore.setStyle("-fx-text-fill: red;");

        // --- Cosa succede quando si preme "Entra" ---
        Runnable entra = () -> {
            String nome = campoNome.getText().trim();   // trim() toglie gli spazi ai lati
            // Regola del protocollo: da 1 a 16 caratteri, solo lettere, cifre e _
            if (!nome.matches("[A-Za-z0-9_]{1,16}")) {
                etichettaErrore.setText("Nome non valido: 1-16 caratteri, solo lettere, cifre e _");
                return;
            }
            etichettaErrore.setText("");
            System.out.println("Login con il nome: " + nome);   // per ora solo in console
        };

        pulsanteEntra.setOnAction(e -> entra.run());   // clic sul pulsante
        campoNome.setOnAction(e -> entra.run());       // tasto Invio nel campo di testo

        // --- Il contenitore: mette gli elementi uno sotto l'altro, al centro ---
        VBox radice = new VBox(12, titolo, campoNome, pulsanteEntra, etichettaErrore);
        radice.setAlignment(Pos.CENTER);
        return radice;
    }
}
