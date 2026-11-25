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
 * Logica della lobby: invia CREATE, LIST, JOIN, ACCEPT e REJECT, e aggiorna
 * il modello con i messaggi del server.
 *   GAMES ...                -> elenco completo
 *   NEW_GAME id nome         -> una partita in più
 *   GAME_REMOVED id          -> una partita in meno
 *   GAME_BUSY id             -> la partita è in corso
 *   GAME_OVER id             -> la partita è terminata
 *   JOIN_REQUEST id nome     -> qualcuno chiede di entrare in una mia partita
 *   JOIN_CANCELLED id nome   -> la richiesta è stata ritirata
 *   ACCEPTED id / REJECTED id -> esito della mia richiesta
 *   START id colore          -> la partita inizia: si passa alla schermata di gioco
 * La grafica è tutta in LobbyView, i dati in ModelloLobby.
 */
public class LobbyController {

    private final Navigatore navigatore;
    private final Sessione sessione;
    private final ModelloLobby modello = new ModelloLobby();
    private final LobbyView view;

    /* Nome dell'avversario della prossima partita, da passare alla schermata di gioco:
       se accetto io è il richiedente, se vengo accettato è il creatore. */
    private String prossimoAvversario = "";

    public LobbyController(Navigatore navigatore, Sessione sessione) {
        this.navigatore = navigatore;
        this.sessione = sessione;
        this.view = new LobbyView(
                sessione.getNomeGiocatore(),
                modello.getPartite(),
                modello.getRichieste(),
                () -> sessione.invia(Protocollo.create()),   // pulsante "Crea partita"
                () -> sessione.invia(Protocollo.list()),     // pulsante "Aggiorna"
                this::unisciti,                              // pulsante "Unisciti"
                this::accetta,                               // "Accetta" su una richiesta
                this::rifiuta);                              // "Rifiuta" su una richiesta

        sessione.setGestoreMessaggi(this::gestisci);
        sessione.invia(Protocollo.list());   // primo elenco delle partite
    }

    public Parent getRadice() {
        return view.getRadice();
    }

    // ---------------- Azioni dell'utente ----------------

    private void unisciti(PartitaInfo partita) {
        sessione.invia(Protocollo.join(partita.id()));
        prossimoAvversario = partita.creatore();
        view.mostraInfo("Richiesta inviata per la partita #" + partita.id()
                + ": aspetta che " + partita.creatore() + " risponda");
    }

    private void accetta(Richiesta richiesta) {
        prossimoAvversario = richiesta.nome();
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
                case "GAME_REMOVED" -> modello.rimuovi(m.argInt(0));
                case "GAME_BUSY" -> modello.cambiaStato(m.argInt(0), "IN_CORSO");
                case "GAME_OVER" -> modello.cambiaStato(m.argInt(0), "TERMINATA");
                case "JOIN_REQUEST" -> {
                    modello.aggiungiRichiesta(new Richiesta(m.argInt(0), m.arg(1)));
                    view.mostraInfo(m.arg(1) + " vuole giocare la partita #" + m.arg(0));
                }
                case "JOIN_CANCELLED" -> {
                    modello.rimuoviRichiesta(m.argInt(0), m.arg(1));
                    view.mostraInfo(m.arg(1) + " ha ritirato la richiesta per la partita #" + m.arg(0));
                }
                case "ACCEPTED" -> view.mostraInfo("Richiesta accettata: la partita sta per iniziare");
                case "REJECTED" -> view.mostraErrore("La tua richiesta per la partita #" + m.arg(0) + " non è stata accettata");
                case "START" -> {
                    // La partita inizia: si passa alla schermata di gioco.
                    // I messaggi successivi (BOARD, TURN) arrivano già al nuovo controller.
                    char colore = m.arg(1).isEmpty() ? 'R' : m.arg(1).charAt(0);
                    navigatore.mostraPartita(m.argInt(0), colore, prossimoAvversario);
                }
                case "ERR" -> view.mostraErrore(testoErrore(m));
                default -> { }   // "OK" e gli altri messaggi: niente da fare
            }
        } catch (NumberFormatException e) {
            // Messaggio malformato (ID non numerico): lo ignoro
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
            case "SERVER_FULL":        return "Il server ha raggiunto il numero massimo di partite";
            case "NOT_LOGGED":         return "Devi prima effettuare l'accesso";
            case "OWN_GAME":           return "Non puoi unirti a una partita creata da te";
            case "ALREADY_REQUESTED":  return "Hai già una richiesta in attesa";
            case "NO_SUCH_GAME":       return "Questa partita non esiste più";
            case "GAME_NOT_AVAILABLE": return "Questa partita non è più disponibile";
            case "REQUESTS_FULL":      return "Troppe richieste per questa partita, riprova più tardi";
            case "NOT_CREATOR":        return "Solo il creatore può accettare o rifiutare";
            case "NO_SUCH_REQUEST":    return "Questa richiesta non esiste più";
            default:                   return "Errore dal server: " + m.riga();
        }
    }
}
