package forza4.model;

import forza4.rete.Protocollo;

/**
 * I dati della partita in corso, come li ha comunicati il server:
 * la griglia, il mio colore, di chi è il turno e come è finita.
 * Le regole (mossa valida, vittoria) restano nel server: qui c'è solo una copia.
 */
public class ModelloPartita {

    /** Come può essere finita la partita */
    public enum Esito { NESSUNO, VITTORIA, SCONFITTA, PAREGGIO }

    private final int id;
    private final String avversario;      // nome dell'avversario ("" se non è noto)
    private char mioColore;               // 'R' (rosso) o 'G' (giallo)
    private final char[][] griglia = new char[Protocollo.RIGHE][Protocollo.COLONNE];
    private boolean mioTurno = false;
    private Esito esito = Esito.NESSUNO;
    private boolean avversarioUscito = false;   // ha lasciato la partita o rifiutato la rivincita
    private boolean vintaATavolino = false;     // l'avversario ha abbandonato MENTRE si giocava
    private boolean rivincitaChiesta = false;   // il giocatore ha già risposto REMATCH YES
    private int[][] filaVincente = null;        // le 4 pedine vincenti {riga, colonna} (WIN_LINE), o null

    public ModelloPartita(int id, char mioColore, String avversario) {
        this.id = id;
        this.mioColore = mioColore;
        this.avversario = avversario;
        svuota();
    }

    /** Nuova manche (START della rivincita): griglia vuota, nessun esito. */
    public void ricomincia(char colore) {
        mioColore = colore;
        svuota();
        mioTurno = false;
        esito = Esito.NESSUNO;
        rivincitaChiesta = false;
        vintaATavolino = false;
        filaVincente = null;
    }

    private void svuota() {
        for (char[] riga : griglia) {
            java.util.Arrays.fill(riga, '.');
        }
    }

    /** Aggiorna la griglia dai 42 caratteri del messaggio BOARD (riga per riga, dall'alto). */
    public void aggiornaGriglia(String testo) {
        if (testo.length() != Protocollo.RIGHE * Protocollo.COLONNE) {
            return;   // messaggio malformato: viene ignorato
        }
        for (int r = 0; r < Protocollo.RIGHE; r++) {
            for (int c = 0; c < Protocollo.COLONNE; c++) {
                griglia[r][c] = testo.charAt(r * Protocollo.COLONNE + c);
            }
        }
    }

    /** true se la colonna ha ancora spazio (la casella in alto è vuota). */
    public boolean colonnaLibera(int colonna) {
        return griglia[0][colonna] == '.';
    }

    /** true se adesso il giocatore può fare una mossa. */
    public boolean possoMuovere() {
        return mioTurno && esito == Esito.NESSUNO;
    }

    // ---- getter e setter ----

    public int getId()                    { return id; }
    public String getAvversario()         { return avversario; }
    public char getMioColore()            { return mioColore; }
    public char casella(int r, int c)     { return griglia[r][c]; }
    public boolean isMioTurno()           { return mioTurno; }
    public void setMioTurno(boolean v)    { mioTurno = v; }
    public Esito getEsito()               { return esito; }
    public void setEsito(Esito e)         { esito = e; }
    public boolean isFinita()             { return esito != Esito.NESSUNO; }
    public boolean isAvversarioUscito()   { return avversarioUscito; }
    public void setAvversarioUscito()     { avversarioUscito = true; }
    public boolean isVintaATavolino()     { return vintaATavolino; }
    public void setVintaATavolino()       { vintaATavolino = true; }
    public boolean isRivincitaChiesta()   { return rivincitaChiesta; }
    public void setRivincitaChiesta()     { rivincitaChiesta = true; }
    public int[][] getFilaVincente()      { return filaVincente; }
    public void setFilaVincente(int[][] f) { filaVincente = f; }
}
