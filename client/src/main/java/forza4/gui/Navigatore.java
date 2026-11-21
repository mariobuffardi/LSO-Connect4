package forza4.gui;

import forza4.gui.views.LobbyView;
import forza4.gui.views.LoginView;
import forza4.rete.Connessione;
import java.io.IOException;
import java.net.URL;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Sa cambiare la schermata mostrata nella finestra e tiene i dati comuni
 * a tutte le schermate: la connessione al server e il nome del giocatore.
 *
 * Regola dei thread: i messaggi del server arrivano dal thread di ascolto di
 * Connessione, ma la finestra si può modificare solo dal thread di JavaFX.
 * Per questo ogni messaggio viene passato alla schermata con Platform.runLater.
 */
public class Navigatore {

    private final Stage stage;
    private Scene scena;   // la scena si crea una volta sola, poi si cambia solo il contenuto

    private Connessione connessione;   // null finché non ci si collega
    private String nomeGiocatore;      // null finché il LOGIN non è riuscito
    private boolean chiusuraVoluta = false;   // true quando l'utente chiude la finestra

    /* Chi riceve i messaggi del server: la schermata mostrata in quel momento. */
    private Consumer<String> gestoreMessaggi = msg -> { };

    public Navigatore(Stage stage) {
        this.stage = stage;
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
        mostra(LoginView.crea(this, errore));
    }

    public void mostraLobby() {
        mostra(LobbyView.crea(this));
    }

    /** La schermata che vuole ricevere i messaggi del server si registra qui. */
    public void setGestoreMessaggi(Consumer<String> gestore) {
        this.gestoreMessaggi = gestore;
    }

    public boolean connesso() {
        return connessione != null;
    }

    /**
     * Apre la connessione al server in un thread separato, perché collegarsi
     * può richiedere tempo e la finestra non deve bloccarsi.
     * Alla fine chiama allaFine sul thread di JavaFX: con null se è andata bene,
     * oppure con il testo dell'errore.
     */
    public void connetti(Consumer<String> allaFine) {
        String host = System.getenv().getOrDefault("SERVER_HOST", "localhost");
        int porta = Integer.parseInt(System.getenv().getOrDefault("SERVER_PORT", "5000"));

        Thread collegamento = new Thread(() -> {
            try {
                Connessione nuova = new Connessione(host, porta);
                Platform.runLater(() -> {
                    connessione = nuova;
                    nuova.avviaAscolto(
                            msg -> Platform.runLater(() -> gestoreMessaggi.accept(msg)),
                            () -> Platform.runLater(this::connessioneChiusa));
                    allaFine.accept(null);
                });
            } catch (IOException e) {
                Platform.runLater(() ->
                        allaFine.accept("Server non raggiungibile (" + host + ":" + porta + ")"));
            }
        }, "collegamento");
        collegamento.setDaemon(true);
        collegamento.start();
    }

    /** Invia un comando al server (se si è collegati). */
    public void invia(String comando) {
        if (connessione != null) {
            connessione.invia(comando);
        }
    }

    /** Chiamato quando il server chiude la connessione o la rete cade. */
    private void connessioneChiusa() {
        connessione = null;
        nomeGiocatore = null;
        if (!chiusuraVoluta) {
            mostraLogin("Connessione con il server persa");
        }
    }

    /** Chiusura della finestra: QUIT al server e chiusura del socket. */
    public void chiudi() {
        chiusuraVoluta = true;
        if (connessione != null) {
            connessione.invia("QUIT");
            connessione.chiudi();
        }
    }

    public String getNomeGiocatore() {
        return nomeGiocatore;
    }

    public void setNomeGiocatore(String nome) {
        this.nomeGiocatore = nome;
    }
}
