package org.gbarillas.inventariorrhh;

import javafx.application.Application;
import javafx.stage.Stage;
import org.gbarillas.inventariorrhh.util.ComprobanteTemporal;
import org.gbarillas.inventariorrhh.util.Errores;
import org.gbarillas.inventariorrhh.util.SceneManager;

/**
 * Punto de entrada de la aplicación JavaFX.
 */
public class InventarioRrhh extends Application {

    @Override
    public void start(Stage stage) {
        Errores.instalarManejadorGlobal();

        stage.setResizable(true);
        stage.setMinWidth(1000);
        stage.setMinHeight(700);

        // Cargar la primera pantalla (crea la Scene internamente)
        SceneManager.switchScene(stage, "login.fxml", "Iniciar Sesión — Inventario RR.HH.");

        // Maximizar DESPUÉS de show() para que JavaFX conozca el
        // tamaño del monitor y pueda maximizar correctamente.
        stage.setMaximized(true);
    }

    @Override
    public void stop() {
        ComprobanteTemporal.limpiarTemporales();
    }

    public static void main(String[] args) {
        Errores.instalarManejadorGlobal();
        launch(args);
    }
}
