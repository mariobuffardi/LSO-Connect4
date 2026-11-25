package forza4.controller;

import forza4.rete.Connessione;
import forza4.rete.Messaggio;
import forza4.rete.Protocollo;
import java.io.IOException;
import java.util.function.Consumer;
import javafx.application.Platform;

/**
 * Quello che resta uguale mentre si cambia schermata:
 * la connessione al server e il nome del giocatore.
 *
 * Regola dei thread: i messaggi del server arrivano dal thread di ascolto di
 * Connessione, ma la finestra si può modificare solo dal thread di JavaFX.
 * Per questo ogni messaggio viene passato al controller con Platform.runLater.
 */
public class Sessione {

    private Connessione connessione;          // null finché non ci si collega
    private String nomeGiocatore;             // null finché il LOGIN non è riuscito
    private boolean chiusuraVoluta = false;   // true quando l'utente chiude la finestra

    /* Chi riceve i messaggi del server: il controller della schermata mostrata. */
    private Consumer<Messaggio> gestoreMessaggi = m -> { };

    /* Cosa fare se la connessione cade da sola (la imposta App). */
    private Runnable allaPerditaConnessione = () -> { };

    /** Il controller della schermata mostrata si registra qui per ricevere i messaggi. */
    public void setGestoreMessaggi(Consumer<Messaggio> gestore) {
        this.gestoreMessaggi = gestore;
    }

    public void setAllaPerditaConnessione(Runnable azione) {
        this.allaPerditaConnessione = azione;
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
                            riga -> Platform.runLater(() -> gestoreMessaggi.accept(Messaggio.da(riga))),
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

    /** Invia un comando al server (se si è collegati). Usare i metodi di Protocollo. */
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
            allaPerditaConnessione.run();
        }
    }

    /** Chiusura della finestra: QUIT al server e chiusura del socket. */
    public void chiudi() {
        chiusuraVoluta = true;
        if (connessione != null) {
            connessione.invia(Protocollo.quit());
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
