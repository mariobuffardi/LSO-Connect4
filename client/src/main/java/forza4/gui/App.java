package forza4.gui;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Interfaccia grafica JavaFX - versione minima.
 * Avvio: mvn javafx:run (dalla cartella client)
 */
public class App extends Application {

    @Override
    public void start(Stage stage) {
        // L'attore: un'etichetta di testo
        Label titolo = new Label("Forza 4");
        titolo.setStyle("-fx-font-size: 28px; -fx-font-weight: bold;");

        // Il contenitore che la mette al centro
        StackPane radice = new StackPane(titolo);

        // La scena (contenuto di 800x600 pixel) e la finestra
        Scene scena = new Scene(radice, 800, 600);
        stage.setTitle("Forza 4");
        stage.setScene(scena);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}