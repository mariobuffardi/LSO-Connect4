package forza4.controller;

import forza4.gui.Navigatore;
import forza4.gui.views.PartitaView;
import forza4.model.ModelloPartita;
import forza4.model.ModelloPartita.Esito;
import forza4.rete.Messaggio;
import forza4.rete.Protocollo;
import javafx.scene.Parent;

/**
 * Logica della schermata di gioco. Invia MOVE, REMATCH e LEAVE, e aggiorna il modello
 * con i messaggi del server:
 *   BOARD <42 caratteri>     -> nuova griglia
 *   TURN YOU / TURN OPP      -> di chi è il turno
 *   WIN_LINE r c r c r c r c -> le 4 pedine vincenti (da evidenziare)
 *   RESULT WIN / LOSE / DRAW -> fine della partita
 *   OPPONENT_LEFT            -> l'avversario ha lasciato (o non vuole la rivincita)
 *   START id colore avversario -> inizia la rivincita
 * Le regole (mossa valida, vittoria) le controlla il server: il client mostra soltanto.
 * L'unico controllo locale è sulla colonna piena, per non inviare una mossa inutile.
 */
public class PartitaController {

    private final Navigatore navigatore;
    private final Sessione sessione;
    private final ModelloPartita modello;
    private final PartitaView view;

    public PartitaController(Navigatore navigatore, Sessione sessione, int id, char colore, String avversario) {
        this.navigatore = navigatore;
        this.sessione = sessione;
        this.modello = new ModelloPartita(id, colore, avversario);
        this.view = new PartitaView(modello, sessione.getNomeGiocatore(),
                this::mossa, this::rivincita, this::torna, this::abbandona);

        sessione.setGestoreMessaggi(this::gestisci);
        view.aggiorna(modello);
    }

    public Parent getRadice() {
        return view.getRadice();
    }

    // ---------------- Azioni dell'utente ----------------

    /** Clic su una colonna della griglia. */
    private void mossa(int colonna) {
        if (!modello.possoMuovere()) {
            return;                                     // non è il turno del giocatore: il clic viene ignorato
        }
        if (!modello.colonnaLibera(colonna)) {
            view.mostraErrore("La colonna è piena, scegline un'altra");
            return;
        }
        modello.setMioTurno(false);                     // niente altri clic finché il server non risponde
        view.mostraInfo("");
        view.aggiorna(modello);
        sessione.invia(Protocollo.move(colonna));
    }

    /** Pulsante "Rivincita". */
    private void rivincita() {
        modello.setRivincitaChiesta();
        sessione.invia(Protocollo.rematch(true));
        view.mostraInfo("Rivincita chiesta: aspetta la risposta di " + nomeAvversario());
        view.aggiorna(modello);
    }

    /** Pulsante "Torna alla lobby" (solo a partita finita). */
    private void torna() {
        if (!modello.isAvversarioUscito()) {
            // La partita aspetta ancora la risposta alla rivincita: si risponde di no
            sessione.invia(Protocollo.rematch(false));
        }
        // Se l'avversario è già uscito, il server ha già chiuso la partita: non serve inviare nulla
        navigatore.mostraLobby();
    }

    /** Pulsante "Abbandona" (durante la partita, dopo la conferma): l'avversario vince a tavolino. */
    private void abbandona() {
        sessione.invia(Protocollo.leave());
        navigatore.mostraLobby();   // la risposta OK arriva alla lobby, che la ignora
    }

    // ---------------- Messaggi del server ----------------

    private void gestisci(Messaggio m) {
        switch (m.tipo()) {
            case "BOARD" -> modello.aggiornaGriglia(m.arg(0));
            case "TURN" -> modello.setMioTurno(m.arg(0).equals("YOU"));
            case "RESULT" -> {
                modello.setMioTurno(false);
                switch (m.arg(0)) {
                    case "WIN"  -> modello.setEsito(Esito.VITTORIA);
                    case "LOSE" -> modello.setEsito(Esito.SCONFITTA);
                    default     -> modello.setEsito(Esito.PAREGGIO);
                }
            }
            case "OPPONENT_LEFT" -> {
                if (modello.isFinita()) {
                    // La partita era già finita: l'esito resta quello vero, salta solo la rivincita
                    view.mostraInfo(nomeAvversario() + " è tornato alla lobby: la rivincita non è più possibile");
                } else {
                    // Ha lasciato mentre si giocava: segue RESULT WIN, vittoria a tavolino
                    modello.setVintaATavolino();
                    view.mostraInfo(nomeAvversario() + " ha abbandonato la partita");
                }
                modello.setAvversarioUscito();
            }
            case "WIN_LINE" -> {
                // 8 numeri: riga e colonna di ognuna delle 4 pedine vincenti
                try {
                    int[][] fila = new int[4][2];
                    for (int k = 0; k < 4; k++) {
                        fila[k][0] = m.argInt(2 * k);
                        fila[k][1] = m.argInt(2 * k + 1);
                    }
                    modello.setFilaVincente(fila);
                } catch (NumberFormatException e) {
                    // messaggio malformato: niente evidenziazione, l'esito arriva comunque
                }
            }
            case "START" -> {
                // Rivincita accettata da tutti e due: si ricomincia con la griglia vuota
                char colore = m.arg(1).isEmpty() ? modello.getMioColore() : m.arg(1).charAt(0);
                modello.ricomincia(colore);
                view.mostraInfo("Rivincita! Si ricomincia");
            }
            case "ERR" -> {
                view.mostraErrore(testoErrore(m));
                if (m.arg(0).equals("COLUMN_FULL") || m.arg(0).equals("BAD_COLUMN")) {
                    modello.setMioTurno(true);   // mossa non valida: il turno resta al giocatore
                }
            }
            default -> { return; }   // OK, NEW_GAME, GAME_BUSY, ...: non riguardano questa schermata
        }
        view.aggiorna(modello);
    }

    private String nomeAvversario() {
        return modello.getAvversario().isEmpty() ? "l'avversario" : modello.getAvversario();
    }

    /** Trasforma il codice di un ERR in un testo per l'utente. */
    private static String testoErrore(Messaggio m) {
        switch (m.arg(0)) {
            case "NOT_YOUR_TURN":       return "Non è il tuo turno";
            case "COLUMN_FULL":         return "La colonna è piena, scegline un'altra";
            case "BAD_COLUMN":          return "Colonna non valida";
            case "NOT_PLAYING":         return "La partita non è in corso";
            case "NO_REMATCH_PENDING":  return "La rivincita non è più possibile";
            default:                    return "Errore dal server: " + m.riga();
        }
    }
}
