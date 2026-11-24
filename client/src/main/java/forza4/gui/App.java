package forza4.gui;

import forza4.controller.Sessione;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Punto di avvio dell'interfaccia grafica JavaFX.
 * Crea la finestra, la sessione (connessione al server) e mostra il login.
 *
 * Organizzazione del client (MVC):
 *   rete/        connessione e protocollo (Connessione, Messaggio, Protocollo)
 *   model/       i dati da mostrare (PartitaInfo, ModelloLobby)
 *   controller/  la logica delle schermate e la Sessione
 *   gui/views/   solo grafica
 * Lo stile è in resources/forza4/stile.css.
 * Avvio: mvn javafx:run (dalla cartella client)
 */
public class App extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("Forza 4");
        stage.setMinWidth(640);
        stage.setMinHeight(480);

        Sessione sessione = new Sessione();
        Navigatore navigatore = new Navigatore(stage, sessione);

        // Se il server chiude la connessione o la rete cade, si torna al login
        sessione.setAllaPerditaConnessione(() -> navigatore.mostraLogin("Connessione con il server persa"));
        navigatore.mostraLogin();

        // Quando si chiude la finestra avvisiamo il server (QUIT) e chiudiamo il socket
        stage.setOnCloseRequest(e -> sessione.chiudi());
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
