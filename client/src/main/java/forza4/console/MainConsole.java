package forza4.console;

import forza4.rete.Connessione;
import forza4.rete.Messaggio;
import forza4.rete.Protocollo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Client in modalità console (usato dentro Docker, dove la GUI non c'è).
 *
 * L'utente scrive comandi semplici in italiano ("crea", "entra 3", "4", ...):
 * il client li traduce nei comandi del protocollo (CREATE, JOIN 3, MOVE 3, ...)
 * e trasforma i messaggi del server in frasi e nella griglia disegnata.
 *
 * Ci sono due thread:
 *   - il thread principale legge la tastiera e invia i comandi;
 *   - il thread di ascolto (dentro Connessione) riceve i messaggi del server.
 * Tutti e due leggono e modificano lo stato qui sotto, quindi i metodi che lo
 * toccano sono synchronized: un solo thread alla volta può usarli.
 *
 * Indirizzo e porta del server si leggono dalle variabili d'ambiente
 * SERVER_HOST e SERVER_PORT; se mancano, si usa localhost:5000.
 */
public class MainConsole {

    // ---------- Colori del terminale (codici ANSI) ----------
    private static final String ROSSO  = "\u001B[31;1m";
    private static final String GIALLO = "\u001B[33;1m";
    private static final String RESET  = "\u001B[0m";

    private final Connessione connessione;
    private final PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
    private final boolean colori = System.console() != null;   // colori solo in un terminale vero
    private volatile boolean uscita = false; // l'utente ha scritto "esci"

    // ---------- Stato del client (condiviso tra i due thread) ----------
    private String nome = null;              // il mio nome, dopo un LOGIN riuscito
    private String nomeInviato = null;       // nome mandato con LOGIN, in attesa di risposta
    private int miaRichiesta = -1;           // ID della partita a cui si è chiesto di entrare (-1 = nessuna)
    private int daEliminare = -1;            // ID della propria partita per cui si è inviato CANCEL_GAME
    private final List<String> richieste = new ArrayList<>();   // "id nome" di chi vuole entrare nelle mie partite

    private boolean inPartita = false;       // in partita (oppure la partita è appena finita)
    private boolean finita = false;          // la partita è finita: si aspetta la rivincita
    private boolean avversarioUscito = false;
    private char mioColore = 'R';
    private String avversario = "";
    private String griglia = ".".repeat(Protocollo.RIGHE * Protocollo.COLONNE);
    private boolean[][] filaVincente = null; // le 4 caselle vincenti, se c'è un vincitore

    private MainConsole(Connessione connessione) {
        this.connessione = connessione;
    }

    public static void main(String[] args) throws IOException {
        String host = System.getenv().getOrDefault("SERVER_HOST", "localhost");
        int porta = Integer.parseInt(System.getenv().getOrDefault("SERVER_PORT", "5000"));

        Connessione connessione;
        try {
            connessione = new Connessione(host, porta);
        } catch (IOException e) {
            System.out.println("Impossibile collegarsi al server " + host + ":" + porta);
            return;
        }
        new MainConsole(connessione).avvia();
    }

    private void avvia() throws IOException {
        // Thread di ascolto: ogni riga del server passa da gestisci()
        connessione.avviaAscolto(this::gestisci, () -> {
            if (!uscita) {
                out.println("\nConnessione chiusa dal server.");
            }
            System.exit(0);
        });

        out.println("=== FORZA 4 ===");
        out.print("Come ti chiami? ");

        // Thread principale: legge la tastiera, una riga alla volta
        BufferedReader tastiera = new BufferedReader(
                new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String riga;
        while ((riga = tastiera.readLine()) != null) {
            if (!eseguiComando(riga.strip())) {
                break;   // "esci"
            }
        }
        uscita = true;
        out.println("Ciao!");
        connessione.invia(Protocollo.quit());
        connessione.chiudi();
    }

    // =====================================================================
    //  TASTIERA -> SERVER
    // =====================================================================

    /** Esegue un comando dell'utente. Restituisce false se l'utente vuole uscire. */
    private synchronized boolean eseguiComando(String riga) {
        if (riga.isEmpty()) {
            return true;
        }
        // "/COMANDO": si manda la riga così com'è (utile per le prove del protocollo)
        if (riga.startsWith("/")) {
            connessione.invia(riga.substring(1));
            return true;
        }

        String[] parti = riga.split(" +");
        String comando = parti[0].toLowerCase();

        if (comando.equals("esci")) {
            return false;
        }

        // Prima del login, quello che si scrive è il nome
        if (nome == null) {
            if (nomeInviato != null) {
                out.println("Aspetta la risposta del server...");
            } else if (!Protocollo.nomeValido(riga)) {
                out.print("Nome non valido (da 1 a " + Protocollo.LUNGHEZZA_MAX_NOME
                        + " caratteri tra lettere, cifre e _). Riprova: ");
            } else {
                nomeInviato = riga;
                connessione.invia(Protocollo.login(riga));
            }
            return true;
        }

        // Un numero da 1 a 7 è una mossa
        if (comando.matches("[0-9]+")) {
            int colonna = comando.length() > 2 ? -1 : Integer.parseInt(comando);
            if (!inPartita || finita) {
                out.println("Non stai giocando una partita.");
            } else if (colonna < 1 || colonna > Protocollo.COLONNE) {
                out.println("Scegli una colonna da 1 a " + Protocollo.COLONNE + ".");
            } else {
                connessione.invia(Protocollo.move(colonna - 1));   // il server conta da 0
            }
            return true;
        }

        switch (comando) {
            case "aiuto" -> stampaAiuto();
            case "lista" -> connessione.invia(Protocollo.list());
            case "crea" -> {
                lasciaPartitaFinita();
                connessione.invia(Protocollo.create());
            }
            case "entra" -> {
                Integer id = leggiId(parti, "entra 3");
                if (id != null) {
                    lasciaPartitaFinita();
                    connessione.invia(Protocollo.join(id));
                }
            }
            case "elimina" -> {
                Integer id = leggiId(parti, "elimina 3");
                if (id != null) {
                    daEliminare = id;
                    connessione.invia(Protocollo.cancelGame(id));
                }
            }
            case "ritira" -> {
                if (miaRichiesta < 0) {
                    out.println("Non hai richieste in attesa.");
                } else {
                    connessione.invia(Protocollo.cancelJoin(miaRichiesta));
                }
            }
            case "accetta", "rifiuta" -> rispondiRichiesta(parti, comando.equals("accetta"));
            case "si", "sì", "no" -> rivincita(!comando.equals("no"));
            case "abbandona" -> {
                if (!inPartita) {
                    out.println("Non sei in una partita.");
                } else {
                    connessione.invia(Protocollo.leave());
                    out.println(finita ? "Sei tornato alla lobby."
                                       : "Hai abbandonato la partita: vince " + avversario + " a tavolino.");
                    inPartita = false;
                }
            }
            default -> out.println("Comando sconosciuto. Scrivi 'aiuto' per l'elenco dei comandi.");
        }
        return true;
    }

    private void stampaAiuto() {
        out.println("""
                Comandi:
                  lista              elenco delle partite
                  crea               crea una nuova partita
                  entra <id>         chiedi di entrare nella partita <id>
                  ritira             ritira la tua richiesta
                  elimina <id>       cancella una tua partita in attesa
                  accetta <nome>     accetta chi vuole entrare nella tua partita
                  rifiuta <nome>     rifiuta la richiesta di <nome>
                  1 ... 7            durante la partita: metti la pedina in quella colonna
                  si / no            a fine partita: rivincita o no
                  abbandona          lascia la partita in corso
                  aiuto              mostra questo elenco
                  esci               chiudi il programma""");
    }

    /** Legge l'ID della partita dal secondo pezzo del comando, o null se manca. */
    private Integer leggiId(String[] parti, String esempio) {
        try {
            return Integer.parseInt(parti[1]);
        } catch (ArrayIndexOutOfBoundsException | NumberFormatException e) {
            out.println("Manca il numero della partita, per esempio: " + esempio);
            return null;
        }
    }

    /** accetta/rifiuta <nome>: l'ID della partita si prende dalla richiesta ricevuta. */
    private void rispondiRichiesta(String[] parti, boolean accetta) {
        if (parti.length < 2) {
            out.println("Scrivi anche il nome, per esempio: " + (accetta ? "accetta" : "rifiuta") + " bob");
            return;
        }
        String chi = parti[1];
        for (String r : richieste) {
            String[] pezzi = r.split(" ");
            if (pezzi[1].equals(chi)) {
                int id = Integer.parseInt(pezzi[0]);
                connessione.invia(accetta ? Protocollo.accept(id, chi) : Protocollo.reject(id, chi));
                if (!accetta) {
                    richieste.remove(r);
                    out.println("Hai rifiutato " + chi + ".");
                }
                return;
            }
        }
        out.println("Nessuna richiesta da " + chi + ".");
    }

    private void rivincita(boolean si) {
        if (!inPartita || !finita) {
            out.println("Non c'è nessuna rivincita da decidere.");
            return;
        }
        connessione.invia(Protocollo.rematch(si));
        if (si) {
            out.println("Aspetto la risposta di " + avversario + "...");
        } else {
            out.println("Niente rivincita: sei tornato alla lobby.");
            inPartita = false;
        }
    }

    /** CREATE o JOIN a partita finita valgono come REMATCH NO (vedi PROTOCOLLO.md): qui basta uscire dalla partita. */
    private void lasciaPartitaFinita() {
        if (inPartita && finita) {
            inPartita = false;
        }
    }

    // =====================================================================
    //  SERVER -> SCHERMO   (eseguito dal thread di ascolto)
    // =====================================================================

    private synchronized void gestisci(String riga) {
        Messaggio m = Messaggio.da(riga);
        try {
            switch (m.tipo()) {
                case "OK"             -> rispostaOk();
                case "ERR"            -> errore(m);
                case "GAMES"          -> stampaElenco(m);
                case "NEW_GAME"       -> nuovaPartita(m.argInt(0), m.arg(1));
                case "GAME_REMOVED"   -> partitaRimossa(m.argInt(0));
                case "JOIN_REQUEST"   -> {
                    richieste.add(m.arg(0) + " " + m.arg(1));
                    out.println(m.arg(1) + " vuole entrare nella tua partita #" + m.arg(0)
                            + ": scrivi 'accetta " + m.arg(1) + "' o 'rifiuta " + m.arg(1) + "'");
                }
                case "JOIN_SENT"      -> {
                    miaRichiesta = m.argInt(0);
                    out.println("Richiesta inviata a " + m.arg(1)
                            + ". Aspetta la risposta (scrivi 'ritira' per annullarla).");
                }
                case "JOIN_CANCELLED" -> richiestaRitirata(m.argInt(0), m.arg(1));
                case "ACCEPTED"       -> miaRichiesta = -1;   // subito dopo arriva START
                case "REJECTED"       -> {
                    if (m.argInt(0) == miaRichiesta) {
                        out.println("La tua richiesta per la partita #" + m.arg(0) + " non è stata accettata.");
                        miaRichiesta = -1;
                    }
                }
                case "START"          -> inizio(m.argInt(0), m.arg(1).charAt(0), m.arg(2));
                case "BOARD"          -> griglia = m.arg(0);   // si disegna con TURN o RESULT
                case "TURN"           -> turno(m.arg(0).equals("YOU"));
                case "WIN_LINE"       -> leggiFilaVincente(m);
                case "RESULT"         -> risultato(m.arg(0));
                case "OPPONENT_LEFT"  -> avversarioUscito();
                default -> { }   // GAME_BUSY, GAME_OVER: riguardano le partite degli altri
            }
        } catch (RuntimeException e) {
            out.println("Messaggio non valido dal server: " + riga);
        }
    }

    private void rispostaOk() {
        if (nome == null && nomeInviato != null) {
            nome = nomeInviato;
            out.println("Ciao " + nome + "!");
            stampaAiuto();
            connessione.invia(Protocollo.list());
        }
        // gli altri OK non servono: l'effetto si vede dai messaggi che seguono
    }

    private void errore(Messaggio m) {
        if (nome == null && nomeInviato != null) {
            nomeInviato = null;
            out.print(m.arg(0).equals("NAME_TAKEN")
                    ? "Nome già usato da un altro giocatore. Scegline un altro: "
                    : "Nome non valido. Riprova: ");
            return;
        }
        daEliminare = -1;   // un eventuale "elimina" in corso non è andato a buon fine
        String testo = switch (m.arg(0)) {
            case "UNKNOWN_COMMAND"    -> "Comando sconosciuto.";
            case "BAD_ARGS"           -> "Comando scritto male.";
            case "ALREADY_IN_GAME"    -> "Stai già giocando una partita.";
            case "NO_SUCH_GAME"       -> "Questa partita non esiste.";
            case "GAME_NOT_AVAILABLE" -> "Questa partita non è in attesa di giocatori.";
            case "OWN_GAME"           -> "Non puoi entrare in una partita creata da te.";
            case "ALREADY_REQUESTED"  -> "Hai già una richiesta in attesa ('ritira' per annullarla).";
            case "REQUESTS_FULL"      -> "Questa partita ha già troppe richieste.";
            case "NOT_CREATOR"        -> "Questa partita non è tua.";
            case "NO_SUCH_REQUEST"    -> "Questa richiesta non esiste più.";
            case "NOT_PLAYING"        -> "Non stai giocando una partita.";
            case "NOT_YOUR_TURN"      -> "Non è il tuo turno, aspetta " + avversario + ".";
            case "BAD_COLUMN"         -> "Colonna non valida.";
            case "COLUMN_FULL"        -> "La colonna è piena, scegline un'altra.";
            case "NO_REMATCH_PENDING" -> "La rivincita non è più possibile.";
            case "TOO_MANY_GAMES"     -> "Hai già 5 partite in attesa: aspetta che qualcuno entri.";
            case "SERVER_FULL"        -> "Il server ha già troppe partite, riprova più tardi.";
            default                   -> "Errore dal server: " + m.riga();
        };
        out.println(testo);
    }

    private void stampaElenco(Messaggio m) {
        if (m.numeroArgomenti() == 0) {
            out.println("Nessuna partita. Creane una con 'crea'.");
            return;
        }
        out.println("Partite:");
        for (String voce : m.argomenti()) {
            String[] p = voce.split(":");   // id:creatore:stato
            if (p.length < 3) {
                continue;
            }
            String stato = switch (p[2]) {
                case "IN_ATTESA" -> "in attesa di un avversario";
                case "IN_CORSO"  -> "in corso";
                case "TERMINATA" -> "finita";
                default          -> p[2];
            };
            String mia = p[1].equals(nome) ? " (tua)" : "";
            out.println("  #" + p[0] + "  di " + p[1] + mia + "  -  " + stato);
        }
    }

    private void nuovaPartita(int id, String creatore) {
        if (creatore.equals(nome)) {
            out.println("Hai creato la partita #" + id + ": aspetta che qualcuno chieda di entrare.");
        } else if (!inPartita) {
            out.println("Nuova partita #" + id + " di " + creatore + " (scrivi 'entra " + id + "').");
        }
    }

    private void partitaRimossa(int id) {
        richieste.removeIf(r -> r.startsWith(id + " "));
        if (id == daEliminare) {
            out.println("Hai eliminato la partita #" + id + ".");
            daEliminare = -1;
        }
        if (id == miaRichiesta) {
            out.println("La partita #" + id + " a cui avevi chiesto di entrare non c'è più.");
            miaRichiesta = -1;
        }
    }

    private void richiestaRitirata(int id, String chi) {
        if (chi.equals(nome)) {
            out.println("Hai ritirato la richiesta per la partita #" + id + ".");
            miaRichiesta = -1;
        } else {
            richieste.remove(id + " " + chi);
            out.println(chi + " ha ritirato la richiesta per la partita #" + id + ".");
        }
    }

    private void inizio(int id, char colore, String nomeAvversario) {
        boolean rivincita = inPartita && finita;
        inPartita = true;
        finita = false;
        avversarioUscito = false;
        filaVincente = null;
        mioColore = colore;
        avversario = nomeAvversario;
        richieste.clear();   // il server ha già cancellato le altre partite in attesa del giocatore
        miaRichiesta = -1;

        out.println();
        out.println(rivincita ? "=== RIVINCITA! ===" : "=== Partita #" + id + " contro " + avversario + " ===");
        out.println("Le tue pedine sono " + pedina(mioColore) + " ("
                + (mioColore == 'R' ? "rosse" : "gialle") + ").");
    }

    private void turno(boolean mio) {
        disegnaGriglia();
        out.println(mio ? "Tocca a te: scegli una colonna (1-" + Protocollo.COLONNE + ")."
                        : "Tocca a " + avversario + "...");
    }

    private void leggiFilaVincente(Messaggio m) {
        filaVincente = new boolean[Protocollo.RIGHE][Protocollo.COLONNE];
        for (int k = 0; k < 4; k++) {
            filaVincente[m.argInt(2 * k)][m.argInt(2 * k + 1)] = true;
        }
    }

    private void risultato(String esito) {
        disegnaGriglia();
        finita = true;
        switch (esito) {
            case "WIN"  -> out.println(avversarioUscito ? "Hai vinto a tavolino!" : "*** HAI VINTO! ***");
            case "LOSE" -> out.println("Hai perso. Ha vinto " + avversario + ".");
            default     -> out.println("Pareggio: la griglia è piena.");
        }
        if (avversarioUscito) {
            inPartita = false;   // a tavolino non c'è rivincita
            out.println("Sei tornato alla lobby.");
        } else {
            out.println("Vuoi la rivincita? Scrivi 'si' o 'no'.");
        }
    }

    private void avversarioUscito() {
        if (finita) {
            out.println(avversario + " è tornato alla lobby: la rivincita non è più possibile.");
            inPartita = false;
        } else {
            out.println(avversario + " ha abbandonato la partita.");   // segue RESULT WIN
        }
        avversarioUscito = true;
    }

    // =====================================================================
    //  DISEGNO DELLA GRIGLIA
    // =====================================================================

    /*  Esempio:
     *     1   2   3   4   5   6   7
     *   |   |   |   |   |   |   |   |
     *   |   |   | X |   |   |   |   |
     *   |   | O | X |(X)|   |   |   |
     *   +---+---+---+---+---+---+---+
     *  Le pedine della fila vincente sono tra parentesi.
     */
    private void disegnaGriglia() {
        StringBuilder sb = new StringBuilder("\n   ");
        for (int c = 1; c <= Protocollo.COLONNE; c++) {
            sb.append(c).append("   ");
        }
        sb.append('\n');
        for (int r = 0; r < Protocollo.RIGHE; r++) {
            sb.append(" |");
            for (int c = 0; c < Protocollo.COLONNE; c++) {
                char cella = griglia.charAt(r * Protocollo.COLONNE + c);
                boolean vincente = filaVincente != null && filaVincente[r][c];
                if (cella == '.') {
                    sb.append("   ");
                } else {
                    sb.append(vincente ? '(' : ' ').append(pedina(cella)).append(vincente ? ')' : ' ');
                }
                sb.append('|');
            }
            sb.append('\n');
        }
        sb.append(" +").append("---+".repeat(Protocollo.COLONNE));
        sb.append("\n   Tu: ").append(pedina(mioColore))
          .append("   ").append(avversario).append(": ").append(pedina(mioColore == 'R' ? 'G' : 'R'));
        out.println(sb);
    }

    /** R -> X rossa, G -> O gialla (colorate solo se il terminale lo permette). */
    private String pedina(char colore) {
        String simbolo = colore == 'R' ? "X" : "O";
        if (!colori) {
            return simbolo;
        }
        return (colore == 'R' ? ROSSO : GIALLO) + simbolo + RESET;
    }
}
