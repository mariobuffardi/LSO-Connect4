package forza4.gui;

import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Punto di avvio dell'interfaccia grafica JavaFX.
 * Crea la finestra e mostra la prima schermata (il login).
 * Le schermate sono nella cartella views/, lo stile in resources/forza4/stile.css.
 * Avvio: mvn javafx:run (dalla cartella client)
 */
public class App extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("Forza 4");
        stage.setMinWidth(640);
        stage.setMinHeight(480);

        Navigatore navigatore = new Navigatore(stage);
        navigatore.mostraLogin();

        // Quando si chiude la finestra avvisiamo il server (QUIT) e chiudiamo il socket
        stage.setOnCloseRequest(e -> navigatore.chiudi());
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
