package forza4.console;

import forza4.rete.Connessione;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Client in modalità console (usato dentro Docker e per i test).
 * Indirizzo e porta del server si leggono dalle variabili d'ambiente
 * SERVER_HOST e SERVER_PORT; se mancano, si usa localhost:5000.
 */
public class MainConsole {

    public static void main(String[] args) throws IOException {
        // 1. Dove si trova il server?
        String host = System.getenv().getOrDefault("SERVER_HOST", "localhost");
        int porta = Integer.parseInt(System.getenv().getOrDefault("SERVER_PORT", "5000"));

        // 2. Connessione
        Connessione connessione = new Connessione(host, porta);

        // 3. Thread di ascolto: stampa ogni messaggio del server
        connessione.avviaAscolto(
                msg -> System.out.println("<< " + msg),
                () -> {
                    System.out.println("Connessione chiusa dal server.");
                    System.exit(0);
                });

        System.out.println("Connesso a " + host + ":" + porta
                + ". Scrivi un comando (QUIT per uscire).");

        // 4. Thread principale: legge la tastiera e invia ogni riga al server
        BufferedReader tastiera = new BufferedReader(
                new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String riga;
        while ((riga = tastiera.readLine()) != null) {
            connessione.invia(riga);
            if (riga.equalsIgnoreCase("QUIT")) {
                break;
            }
        }

        // 5. Uscita
        connessione.chiudi();
    }
}