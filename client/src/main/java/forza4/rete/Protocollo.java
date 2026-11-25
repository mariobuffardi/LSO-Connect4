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

    public static String quit() {
        return "QUIT";
    }

    // ---------------- Regole di formato ----------------

    public static final int LUNGHEZZA_MAX_NOME = 16;

    /** Nome valido: da 1 a 16 caratteri, solo lettere, cifre e _ */
    public static boolean nomeValido(String nome) {
        return nome != null && nome.matches("[A-Za-z0-9_]{1," + LUNGHEZZA_MAX_NOME + "}");
    }
}
