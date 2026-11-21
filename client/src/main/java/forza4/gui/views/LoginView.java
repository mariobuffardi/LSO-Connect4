package forza4.gui.views;

import forza4.gui.Navigatore;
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
 * Schermata di login: il giocatore sceglie il nome, il client si collega
 * al server e invia LOGIN <nome>.
 *   OK              -> si passa alla lobby
 *   ERR NAME_TAKEN  -> nome già usato da un altro giocatore
 *   ERR BAD_ARGS    -> nome non valido
 */
public class LoginView {

    /** Costruisce la schermata e la restituisce, pronta da mostrare.
        "errore" è un messaggio da mostrare subito (vuoto = nessuno). */
    public static Parent crea(Navigatore navigatore, String errore) {
        // --- Gli elementi della schermata ---
        HBox pedine = new HBox(8, pedina("rossa"), pedina("gialla"), pedina("rossa"), pedina("gialla"));
        pedine.setAlignment(Pos.CENTER);

        Label titolo = new Label("Forza 4");
        titolo.getStyleClass().add("titolo");

        Label sottotitolo = new Label("Allinea quattro pedine prima del tuo avversario");
        sottotitolo.getStyleClass().add("sottotitolo");

        TextField campoNome = new TextField();
        campoNome.setPromptText("Il tuo nome");   // testo grigio mostrato quando il campo è vuoto
        campoNome.setMaxWidth(260);

        Button pulsanteEntra = new Button("Entra");
        pulsanteEntra.getStyleClass().add("primario");
        pulsanteEntra.setDefaultButton(true);      // il tasto Invio equivale al clic
        pulsanteEntra.setMaxWidth(260);

        // Scritta per gli errori e per lo stato della connessione
        Label etichettaErrore = new Label(errore);
        etichettaErrore.getStyleClass().add("errore");
        Label etichettaInfo = new Label();
        etichettaInfo.getStyleClass().add("info");

        // Blocca o sblocca il modulo mentre si aspetta il server
        Consumer<Boolean> blocca = attesa -> {
            campoNome.setDisable(attesa);
            pulsanteEntra.setDisable(attesa);
            etichettaInfo.setText(attesa ? "Accesso in corso..." : "");
        };

        // --- Cosa succede quando si preme "Entra" ---
        pulsanteEntra.setOnAction(e -> {
            String nome = campoNome.getText().trim();   // trim() toglie gli spazi ai lati
            // Regola del protocollo: da 1 a 16 caratteri, solo lettere, cifre e _
            if (!nome.matches("[A-Za-z0-9_]{1,16}")) {
                etichettaErrore.setText("Nome non valido: 1-16 caratteri, solo lettere, cifre e _");
                return;
            }
            etichettaErrore.setText("");
            blocca.accept(true);

            // Risposte del server mentre siamo in questa schermata
            navigatore.setGestoreMessaggi(msg -> {
                if (msg.startsWith("OK benvenuto")) {
                    return;                                   // saluto iniziale: niente da fare
                }
                if (msg.equals("OK")) {                       // LOGIN riuscito
                    navigatore.setNomeGiocatore(nome);
                    navigatore.mostraLobby();
                } else if (msg.startsWith("ERR")) {
                    blocca.accept(false);
                    etichettaErrore.setText(testoErrore(msg));
                }
            });

            if (navigatore.connesso()) {
                navigatore.invia("LOGIN " + nome);            // riprovo con un altro nome
            } else {
                navigatore.connetti(problema -> {
                    if (problema != null) {                   // server spento o irraggiungibile
                        blocca.accept(false);
                        etichettaErrore.setText(problema);
                    } else {
                        navigatore.invia("LOGIN " + nome);
                    }
                });
            }
        });

        // --- La scheda bianca al centro, su uno sfondo colorato ---
        VBox scheda = new VBox(14, pedine, titolo, sottotitolo, campoNome, pulsanteEntra,
                etichettaInfo, etichettaErrore);
        scheda.setAlignment(Pos.CENTER);
        scheda.getStyleClass().add("scheda");
        scheda.setMaxWidth(420);
        scheda.setMaxHeight(VBox.USE_PREF_SIZE);

        StackPane radice = new StackPane(scheda);
        radice.getStyleClass().add("sfondo");
        return radice;
    }

    /** Una pedina decorativa (cerchio rosso o giallo). */
    private static Circle pedina(String colore) {
        Circle cerchio = new Circle(11);
        cerchio.getStyleClass().addAll("pedina", colore);
        return cerchio;
    }

    /** Trasforma un ERR del server in un testo per l'utente. */
    private static String testoErrore(String msg) {
        String[] parti = msg.split(" ");
        String codice = parti.length > 1 ? parti[1] : "";
        switch (codice) {
            case "NAME_TAKEN":     return "Questo nome è già in uso: scegline un altro";
            case "BAD_ARGS":       return "Nome non valido: 1-16 caratteri, solo lettere, cifre e _";
            case "ALREADY_LOGGED": return "Hai già effettuato l'accesso";
            default:               return "Errore dal server: " + msg;
        }
    }
}
