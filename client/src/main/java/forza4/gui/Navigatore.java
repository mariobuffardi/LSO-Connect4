package forza4.gui;

import forza4.controller.LobbyController;
import forza4.controller.LoginController;
import forza4.controller.PartitaController;
import forza4.controller.Sessione;
import java.net.URL;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Sa cambiare la schermata mostrata nella finestra.
 * Per ogni schermata crea il suo controller, che a sua volta crea la view.
 * La connessione e il nome del giocatore stanno nella Sessione.
 */
public class Navigatore {

    private final Stage stage;
    private final Sessione sessione;
    private Scene scena;   // la scena si crea una volta sola, poi si cambia solo il contenuto

    public Navigatore(Stage stage, Sessione sessione) {
        this.stage = stage;
        this.sessione = sessione;
    }

    /** Mostra il contenuto dato nella finestra. */
    private void mostra(Parent contenuto) {
        if (scena == null) {
            scena = new Scene(contenuto, 800, 600);
            URL stile = getClass().getResource("/forza4/stile.css");
            if (stile != null) {
                scena.getStylesheets().add(stile.toExternalForm());
            }
            stage.setScene(scena);
        } else {
            scena.setRoot(contenuto);
        }
    }

    public void mostraLogin() {
        mostraLogin("");
    }

    /** Mostra il login con un messaggio di errore (vuoto = nessun errore). */
    public void mostraLogin(String errore) {
        mostra(new LoginController(this, sessione, errore).getRadice());
    }

    public void mostraLobby() {
        mostra(new LobbyController(this, sessione).getRadice());
    }

    /** Mostra la schermata di gioco della partita "id": il mio colore e il nome dell'avversario. */
    public void mostraPartita(int id, char colore, String avversario) {
        mostra(new PartitaController(this, sessione, id, colore, avversario).getRadice());
    }
}
