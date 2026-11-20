package forza4.gui;

import forza4.gui.views.LoginView;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Sa cambiare la schermata mostrata nella finestra.
 * Ogni schermata (view) chiama i metodi di questa classe per passare alla successiva,
 * senza sapere come si cambia scena.
 */
public class Navigatore {

    private final Stage stage;
    private Scene scena;   // la scena si crea una volta sola, poi si cambia solo il contenuto

    public Navigatore(Stage stage) {
        this.stage = stage;
    }

    /** Mostra il contenuto dato nella finestra. */
    private void mostra(Parent contenuto) {
        if (scena == null) {
            scena = new Scene(contenuto, 800, 600);
            stage.setScene(scena);
        } else {
            scena.setRoot(contenuto);
        }
    }

    public void mostraLogin() {
        mostra(LoginView.crea(this));
    }
}
