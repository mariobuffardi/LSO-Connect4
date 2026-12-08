package forza4.controller;

import forza4.gui.Navigatore;
import forza4.gui.views.LoginView;
import forza4.rete.Messaggio;
import forza4.rete.Protocollo;
import javafx.scene.Parent;

/**
 * Logica della schermata di login: controlla il nome, si collega al server,
 * invia LOGIN <nome> e reagisce alla risposta.
 *   OK              -> si passa alla lobby
 *   ERR NAME_TAKEN  -> nome già usato da un altro giocatore
 *   ERR BAD_ARGS    -> nome non valido
 * La grafica è tutta in LoginView.
 */
public class LoginController {

    private static final String TESTO_NOME_NON_VALIDO =
            "Nome non valido: rispetta le regole sopra";   // le regole sono sotto il campo, sopra il riquadro di errore

    private final Navigatore navigatore;
    private final Sessione sessione;
    private final LoginView view;

    /** "errore" è un messaggio da mostrare subito (vuoto = nessuno). */
    public LoginController(Navigatore navigatore, Sessione sessione, String errore) {
        this.navigatore = navigatore;
        this.sessione = sessione;
        this.view = new LoginView(this::entra);   // la view chiama entra() quando si preme "Entra"
        view.mostraErrore(errore);
    }

    public Parent getRadice() {
        return view.getRadice();
    }

    /** L'utente ha premuto "Entra" con questo nome. */
    private void entra(String nome) {
        if (!Protocollo.nomeValido(nome)) {
            view.mostraErrore(TESTO_NOME_NON_VALIDO);
            return;
        }
        view.mostraErrore("");
        view.setInAttesa(true);

        // Durante il login le risposte del server arrivano qui
        sessione.setGestoreMessaggi(m -> rispostaLogin(m, nome));

        if (sessione.connesso()) {
            sessione.invia(Protocollo.login(nome));   // connessione già aperta: nuovo tentativo con un altro nome
        } else {
            sessione.connetti(problema -> {
                if (problema != null) {               // server spento o irraggiungibile
                    view.setInAttesa(false);
                    view.mostraErrore(problema);
                } else {
                    sessione.invia(Protocollo.login(nome));
                }
            });
        }
    }

    private void rispostaLogin(Messaggio m, String nome) {
        if (m.haTipo("OK") && m.numeroArgomenti() == 0) {   // LOGIN riuscito ("OK benvenuto" ha un argomento)
            sessione.setNomeGiocatore(nome);
            navigatore.mostraLobby();
        } else if (m.haTipo("ERR")) {
            view.setInAttesa(false);
            view.mostraErrore(testoErrore(m));
        }
        // "OK benvenuto" (saluto iniziale) e altri messaggi: niente da fare
    }

    /** Trasforma un ERR del server in un testo per l'utente. */
    private static String testoErrore(Messaggio m) {
        switch (m.arg(0)) {
            case "NAME_TAKEN":     return "Questo nome è già in uso: scegline un altro";
            case "BAD_ARGS":       return TESTO_NOME_NON_VALIDO;
            case "ALREADY_LOGGED": return "Hai già effettuato l'accesso";
            default:               return "Errore dal server: " + m.riga();
        }
    }
}
