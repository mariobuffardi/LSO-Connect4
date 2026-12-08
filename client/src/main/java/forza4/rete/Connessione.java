package forza4.rete;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/**
 * Gestisce la comunicazione con il server: una riga di testo per messaggio.
 * Un thread dedicato resta sempre in ascolto, perché il server può inviare
 * notifiche in qualsiasi momento (nuove partite, richieste di join, ...).
 * È usata sia dalla GUI sia dalla modalità console.
 */
public class Connessione {

    private final Socket socket;
    private final BufferedReader in;    // per leggere dal server
    private final PrintWriter out;      // per scrivere al server

    /** Apre la connessione verso il server. */
    public Connessione(String host, int porta) throws IOException {
        socket = new Socket(host, porta);
        in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
    }

    /**
     * Avvia il thread che riceve i messaggi.
     * @param gestoreMessaggi cosa fare con ogni riga ricevuta
     * @param allaChiusura    cosa fare quando la connessione si chiude
     */
    public void avviaAscolto(Consumer<String> gestoreMessaggi, Runnable allaChiusura) {
        Thread ascolto = new Thread(() -> {
            try {
                String riga;
                while ((riga = in.readLine()) != null) {
                    gestoreMessaggi.accept(riga);
                }
            } catch (IOException e) {
                // connessione interrotta
            }
            allaChiusura.run();
        }, "ascolto-server");
        ascolto.setDaemon(true);
        ascolto.start();
    }

    /** Invia un comando al server (una riga). */
    public void invia(String comando) {
        out.println(comando);
    }

    /** Chiude la connessione. */
    public void chiudi() {
        try {
            socket.close();
        } catch (IOException ignorata) {
            // la connessione si sta chiudendo comunque
        }
    }
}