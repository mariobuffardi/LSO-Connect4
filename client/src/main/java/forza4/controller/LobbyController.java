package forza4.controller;

import forza4.gui.Navigatore;
import forza4.gui.views.LobbyView;
import forza4.model.ModelloLobby;
import forza4.model.PartitaInfo;
import forza4.model.Richiesta;
import forza4.rete.Messaggio;
import forza4.rete.Protocollo;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Parent;

/**
 * Logica della lobby: invia CREATE, LIST, JOIN, CANCEL_JOIN, CANCEL_GAME, ACCEPT e REJECT, e aggiorna
 * il modello con i messaggi del server.
 *   GAMES ...                -> elenco completo
 *   NEW_GAME id nome         -> una partita in più
 *   GAME_REMOVED id          -> una partita in meno
 *   GAME_BUSY id             -> la partita è in corso
 *   GAME_OVER id             -> la partita è terminata
 *   JOIN_SENT id creatore    -> la mia richiesta è registrata
 *   JOIN_REQUEST id nome     -> qualcuno chiede di entrare in una mia partita
 *   JOIN_CANCELLED id nome   -> una richiesta è stata ritirata (anche la mia, se nome sono io)
 *   ACCEPTED id / REJECTED id -> esito della mia richiesta
 *   START id colore avversario -> la partita inizia: si passa alla schermata di gioco
 *   ERR codice               -> errore mostrato nella barra in basso
 * La grafica è tutta in LobbyView, i dati in ModelloLobby.
 */
public class LobbyController {

    private final Navigatore navigatore;
    private final Sessione sessione;
    private final ModelloLobby modello = new ModelloLobby();
    private final LobbyView view;

    public LobbyController(Navigatore navigatore, Sessione sessione) {
        this.navigatore = navigatore;
        this.sessione = sessione;
        // La view mostra i dati del modello e avvisa il controller dei clic tramite LobbyView.Azioni
        this.view = new LobbyView(sessione.getNomeGiocatore(), modello, new LobbyView.Azioni() {
            @Override public void creaPartita()                { sessione.invia(Protocollo.create()); }
            @Override public void aggiorna()                   { sessione.invia(Protocollo.list()); }
            @Override public void unisciti(PartitaInfo p)      { LobbyController.this.unisciti(p); }
            @Override public void accetta(Richiesta r)         { LobbyController.this.accetta(r); }
            @Override public void rifiuta(Richiesta r)         { LobbyController.this.rifiuta(r); }
            @Override public void annullaRichiesta()           { LobbyController.this.annullaRichiesta(); }
            @Override public void elimina(PartitaInfo p)       { sessione.invia(Protocollo.cancelGame(p.id())); }
        });
        view.mostraInfo("Ciao " + sessione.getNomeGiocatore() + "! Crea una partita o unisciti a un avversario.");

        sessione.setGestoreMessaggi(this::gestisci);
        sessione.invia(Protocollo.list());   // primo elenco delle partite
    }

    public Parent getRadice() {
        return view.getRadice();
    }

    // ---------------- Azioni dell'utente ----------------

    private void unisciti(PartitaInfo partita) {
        // La richiesta compare solo quando il server la conferma (JOIN_SENT)
        sessione.invia(Protocollo.join(partita.id()));
    }

    /** Pulsante "Annulla" sulla mia richiesta in attesa. */
    private void annullaRichiesta() {
        PartitaInfo richiesta = modello.getMiaRichiesta();
        if (richiesta != null) {
            // La richiesta sparisce quando il server conferma (JOIN_CANCELLED)
            sessione.invia(Protocollo.cancelJoin(richiesta.id()));
        }
    }

    private void accetta(Richiesta richiesta) {
        sessione.invia(Protocollo.accept(richiesta.idPartita(), richiesta.nome()));
    }

    private void rifiuta(Richiesta richiesta) {
        sessione.invia(Protocollo.reject(richiesta.idPartita(), richiesta.nome()));
        modello.rimuoviRichiesta(richiesta.idPartita(), richiesta.nome());
    }

    // ---------------- Messaggi del server ----------------

    /** Un messaggio del server (arriva già sul thread di JavaFX, vedi Sessione). */
    private void gestisci(Messaggio m) {
        try {
            switch (m.tipo()) {
                case "GAMES" -> modello.sostituisciTutte(leggiElenco(m));
                case "NEW_GAME" -> {
                    int id = m.argInt(0);
                    String creatore = m.arg(1);
                    modello.aggiungi(new PartitaInfo(id, creatore, "IN_ATTESA"));
                    if (creatore.equals(sessione.getNomeGiocatore())) {
                        view.mostraInfo("Hai creato la partita #" + id + ": in attesa di un avversario");
                    }
                }
                case "GAME_REMOVED" -> {
                    PartitaInfo tolta = modello.trova(m.argInt(0));
                    if (tolta != null && tolta.creatore().equals(sessione.getNomeGiocatore())) {
                        view.mostraInfo("La partita #" + tolta.id() + " è stata eliminata");
                    }
                    modello.rimuovi(m.argInt(0));
                    modello.togliMiaRichiesta(m.argInt(0));   // se la mia richiesta era per questa partita, non esiste più
                }
                case "JOIN_SENT" -> {
                    int id = m.argInt(0);
                    modello.setMiaRichiesta(new PartitaInfo(id, m.arg(1), "IN_ATTESA"));
                    view.mostraInfo("Richiesta inviata per la partita #" + id
                            + ": aspetta che " + m.arg(1) + " risponda");
                }
                case "GAME_BUSY" -> modello.cambiaStato(m.argInt(0), "IN_CORSO");
                case "GAME_OVER" -> modello.cambiaStato(m.argInt(0), "TERMINATA");
                case "JOIN_REQUEST" -> {
                    modello.aggiungiRichiesta(new Richiesta(m.argInt(0), m.arg(1)));
                    view.mostraInfo(m.arg(1) + " vuole giocare la partita #" + m.arg(0));
                }
                case "JOIN_CANCELLED" -> {
                    if (m.arg(1).equals(sessione.getNomeGiocatore())) {
                        // Conferma del mio CANCEL_JOIN
                        modello.togliMiaRichiesta(m.argInt(0));
                        view.mostraInfo("Hai annullato la richiesta per la partita #" + m.arg(0));
                    } else {
                        // Qualcuno ha ritirato la richiesta per una mia partita
                        modello.rimuoviRichiesta(m.argInt(0), m.arg(1));
                        view.mostraInfo(m.arg(1) + " ha ritirato la richiesta per la partita #" + m.arg(0));
                    }
                }
                case "ACCEPTED" -> {
                    modello.togliMiaRichiesta(m.argInt(0));
                    view.mostraInfo("Richiesta accettata: la partita sta per iniziare");
                }
                case "REJECTED" -> {
                    modello.togliMiaRichiesta(m.argInt(0));
                    view.mostraErrore("La tua richiesta per la partita #" + m.arg(0) + " non è stata accettata");
                }
                case "START" -> {
                    // La partita inizia: si passa alla schermata di gioco.
                    // Colore e avversario li dice il server: START <id> <colore> <avversario>
                    // I messaggi successivi (BOARD, TURN) arrivano già al nuovo controller.
                    char colore = m.arg(1).isEmpty() ? 'R' : m.arg(1).charAt(0);
                    navigatore.mostraPartita(m.argInt(0), colore, m.arg(2));
                }
                case "ERR" -> view.mostraErrore(testoErrore(m));
                default -> { }   // "OK" e gli altri messaggi: niente da fare
            }
        } catch (NumberFormatException e) {
            // Messaggio malformato (ID non numerico): viene ignorato
        }
    }

    /** GAMES 1:ada:IN_ATTESA 2:bob:IN_CORSO -> elenco di PartitaInfo */
    private static List<PartitaInfo> leggiElenco(Messaggio m) {
        List<PartitaInfo> elenco = new ArrayList<>();
        for (String voce : m.argomenti()) {
            String[] campi = voce.split(":");   // id:creatore:stato
            if (campi.length == 3) {
                elenco.add(new PartitaInfo(Integer.parseInt(campi[0]), campi[1], campi[2]));
            }
        }
        return elenco;
    }

    /** Trasforma il codice di un ERR in un testo per l'utente. */
    private static String testoErrore(Messaggio m) {
        switch (m.arg(0)) {
            case "ALREADY_IN_GAME":    return "Stai già giocando una partita";
            case "TOO_MANY_GAMES":     return "Hai già 5 partite in attesa: aspetta che qualcuno si unisca";
            case "SERVER_FULL":        return "Il server ha raggiunto il numero massimo di partite";
            case "NOT_LOGGED":         return "Devi prima effettuare l'accesso";
            case "OWN_GAME":           return "Non puoi unirti a una partita creata da te";
            case "ALREADY_REQUESTED":  return "Hai già una richiesta in attesa";
            case "NO_SUCH_GAME":       return "Questa partita non esiste più";
            case "GAME_NOT_AVAILABLE": return "Questa partita non è più disponibile";
            case "REQUESTS_FULL":      return "Troppe richieste per questa partita, riprova più tardi";
            case "NOT_CREATOR":        return "Questa partita non è tua";
            case "NO_SUCH_REQUEST":    return "Questa richiesta non esiste più";
            default:                   return "Errore dal server: " + m.riga();
        }
    }
}
