package forza4.controller;

import forza4.gui.views.LobbyView;
import forza4.model.ModelloLobby;
import forza4.model.PartitaInfo;
import forza4.rete.Messaggio;
import forza4.rete.Protocollo;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Parent;

/**
 * Logica della lobby: invia CREATE e LIST, e aggiorna il modello
 * con i messaggi del server.
 *   GAMES ...         -> elenco completo
 *   NEW_GAME id nome  -> una partita in più
 *   GAME_REMOVED id   -> una partita in meno
 *   GAME_BUSY id      -> la partita è in corso
 *   GAME_OVER id      -> la partita è terminata
 * La grafica è tutta in LobbyView, i dati in ModelloLobby.
 */
public class LobbyController {

    private final Sessione sessione;
    private final ModelloLobby modello = new ModelloLobby();
    private final LobbyView view;

    public LobbyController(Sessione sessione) {
        this.sessione = sessione;
        this.view = new LobbyView(
                sessione.getNomeGiocatore(),
                modello.getPartite(),
                () -> sessione.invia(Protocollo.create()),   // pulsante "Crea partita"
                () -> sessione.invia(Protocollo.list()));    // pulsante "Aggiorna"

        sessione.setGestoreMessaggi(this::gestisci);
        sessione.invia(Protocollo.list());   // primo elenco delle partite
    }

    public Parent getRadice() {
        return view.getRadice();
    }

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
                case "ERR" -> view.mostraErrore(testoErrore(m));
                default -> { }   // "OK" e i messaggi delle fasi successive: per ora niente da fare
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
            case "ALREADY_IN_GAME": return "Stai già giocando una partita";
            case "SERVER_FULL":     return "Il server ha raggiunto il numero massimo di partite";
            case "NOT_LOGGED":      return "Devi prima effettuare l'accesso";
            default:                return "Errore dal server: " + m.riga();
        }
    }
}
