package forza4.gui;

import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Punto di avvio dell'interfaccia grafica JavaFX.
 * Crea la finestra e mostra la prima schermata (il login).
 * Le schermate sono nella cartella views/.
 * Avvio: mvn javafx:run (dalla cartella client)
 */
public class App extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("Forza 4");
        Navigatore navigatore = new Navigatore(stage);
        navigatore.mostraLogin();
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
