package forza4.rete;

import java.util.Arrays;

/**
 * Una riga ricevuta dal server, già divisa in tipo (la prima parola)
 * e argomenti (le parole successive).
 *
 * Esempio: Messaggio.da("NEW_GAME 3 ada")
 *   tipo()    -> "NEW_GAME"
 *   argInt(0) -> 3
 *   arg(1)    -> "ada"
 *
 * Così il resto del client non deve usare split() e parseInt() sulle stringhe.
 */
public record Messaggio(String tipo, String[] argomenti, String riga) {

    /** Divide una riga del server in tipo e argomenti. */
    public static Messaggio da(String riga) {
        String pulita = riga.strip();
        if (pulita.isEmpty()) {
            return new Messaggio("", new String[0], riga);
        }
        String[] parti = pulita.split(" +");   // uno o più spazi
        return new Messaggio(parti[0], Arrays.copyOfRange(parti, 1, parti.length), riga);
    }

    /** true se il messaggio è di questo tipo (es. haTipo("ERR")). */
    public boolean haTipo(String tipoCercato) {
        return tipo.equals(tipoCercato);
    }

    public int numeroArgomenti() {
        return argomenti.length;
    }

    /** L'argomento in posizione i (da 0), oppure "" se non c'è. */
    public String arg(int i) {
        return i < argomenti.length ? argomenti[i] : "";
    }

    /** L'argomento in posizione i come numero. Lancia NumberFormatException se non lo è. */
    public int argInt(int i) {
        return Integer.parseInt(arg(i));
    }
}
