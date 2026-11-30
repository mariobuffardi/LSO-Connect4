package forza4.rete;

/**
 * Tutti i comandi che il client invia al server, scritti in un solo posto,
 * e le regole di formato che il client deve conoscere (vedi docs/PROTOCOLLO.md).
 *
 * Esempio: Protocollo.login("ada") -> "LOGIN ada"
 *
 * Se il protocollo cambia, si modifica solo questa classe.
 */
public final class Protocollo {

    private Protocollo() { }   // classe di sole funzioni statiche: non si crea

    // ---------------- Comandi client -> server ----------------

    public static String login(String nome) {
        return "LOGIN " + nome;
    }

    public static String create() {
        return "CREATE";
    }

    public static String list() {
        return "LIST";
    }

    /** Chiede di entrare nella partita con questo ID. */
    public static String join(int idPartita) {
        return "JOIN " + idPartita;
    }

    /** Ritira la propria richiesta per la partita con questo ID. */
    public static String cancelJoin(int idPartita) {
        return "CANCEL_JOIN " + idPartita;
    }

    /** Il creatore cancella una sua partita ancora in attesa. */
    public static String cancelGame(int idPartita) {
        return "CANCEL_GAME " + idPartita;
    }

    /** Il creatore accetta la richiesta di "nome" per la partita "idPartita". */
    public static String accept(int idPartita, String nome) {
        return "ACCEPT " + idPartita + " " + nome;
    }

    /** Il creatore rifiuta la richiesta di "nome" per la partita "idPartita". */
    public static String reject(int idPartita, String nome) {
        return "REJECT " + idPartita + " " + nome;
    }

    /** Mette una pedina nella colonna (da 0 a COLONNE-1). */
    public static String move(int colonna) {
        return "MOVE " + colonna;
    }

    /** Risposta alla rivincita: true = YES, false = NO. */
    public static String rematch(boolean si) {
        return si ? "REMATCH YES" : "REMATCH NO";
    }

    /** Lascia la partita in corso (l'avversario vince a tavolino). */
    public static String leave() {
        return "LEAVE";
    }

    public static String quit() {
        return "QUIT";
    }

    // ---------------- Regole di formato ----------------

    public static final int LUNGHEZZA_MAX_NOME = 16;
    public static final int RIGHE = 6;
    public static final int COLONNE = 7;

    /** Nome valido: da 1 a 16 caratteri, solo lettere, cifre e _ */
    public static boolean nomeValido(String nome) {
        return nome != null && nome.matches("[A-Za-z0-9_]{1," + LUNGHEZZA_MAX_NOME + "}");
    }
}
