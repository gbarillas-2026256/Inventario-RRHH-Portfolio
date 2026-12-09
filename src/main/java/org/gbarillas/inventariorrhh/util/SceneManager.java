package org.gbarillas.inventariorrhh.util;

import java.io.IOException;
import java.net.URL;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Administra la carga y el cambio de escenas FXML.
 *
 * Uso típico:
 *   SceneManager.switchScene(stage, "login.fxml", "Iniciar Sesión");
 *
 * ¿Por qué una clase aparte?
 * - El código para cargar un FXML, crear una Scene y aplicarla al Stage
 *   se repite en cada controller. Aquí se centraliza.
 * - El CSS global (app.css) y el tema claro/oscuro se aplican
 *   automáticamente desde aquí.
 *
 * Comportamiento de ventana:
 * - En el primer cambio se crea la Scene y se llama stage.show().
 * - En cambios posteriores se reutiliza la Scene existente: solo se
 *   intercambia el nodo raíz (setRoot). Esto evita que JavaFX
 *   recalcule el tamaño de la ventana y pierda el estado maximizado.
 * - Los botones minimizar/maximizar/cerrar siempre quedan visibles
 *   porque el Stage se inicializa con StageStyle.DECORATED (default).
 */
public final class SceneManager {

    // Ruta base donde viven los archivos FXML dentro de resources
    private static final String FXML_PATH = "/org/gbarillas/inventariorrhh/fxml/";

    // CSS global — se inyecta una sola vez en la Scene
    private static final String CSS_PATH = "/org/gbarillas/inventariorrhh/styles/app.css";

    private SceneManager() {
    }

    /**
     * Carga un archivo FXML y reemplaza el contenido de la ventana.
     *
     * Si el Stage ya tiene una Scene, solo cambia el nodo raíz (root)
     * para conservar tamaño, posición y estado maximizado de la ventana.
     * Si todavía no tiene Scene (primer arranque), crea una nueva y
     * muestra la ventana.
     *
     * @param stage    la ventana principal (se obtiene desde cualquier nodo con
     *                 (Stage) nodo.getScene().getWindow())
     * @param fxmlFile nombre del archivo FXML (ej: "login.fxml")
     * @param title    título de la ventana
     */
    public static void switchScene(Stage stage, String fxmlFile, String title) {
        try {
            URL fxmlUrl = SceneManager.class.getResource(FXML_PATH + fxmlFile);
            if (fxmlUrl == null) {
                throw new IOException("No se encontró el recurso FXML: " + fxmlFile);
            }
            FXMLLoader loader = new FXMLLoader(fxmlUrl);
            Parent root = loader.load();

            if (stage.getScene() != null) {
                // ── Ya hay escena: solo intercambiar el contenido ──
                // Preservamos isMaximized, tamaño y posición.
                stage.getScene().setRoot(root);
            } else {
                // ── Primera vez: crear la Scene y mostrar la ventana ──
                Scene scene = new Scene(root);
                stage.setScene(scene);
                applyCss(scene);
                ThemeManager.applyTheme(scene);
                stage.show();
            }

            // ── Inyectar CSS global y tema si aún no están aplicados ──
            applyCss(stage.getScene());
            ThemeManager.applyTheme(stage.getScene());

            stage.setTitle(title);

        } catch (IOException | RuntimeException e) {
            Errores.mostrar("Error interno", "Cambiar pantalla a " + fxmlFile, e);
        }
    }

    /**
     * Carga un FXML y devuelve el controller asociado.
     * Útil cuando necesitás pasarle datos al controller antes de mostrarlo.
     *
     * @param fxmlFile nombre del archivo FXML
     * @return el FXMLLoader ya cargado (loader.getController() devuelve el controller)
     */
    public static FXMLLoader loadFXML(String fxmlFile) throws IOException {
        FXMLLoader loader = new FXMLLoader(
                SceneManager.class.getResource(FXML_PATH + fxmlFile)
        );
        loader.load();
        return loader;
    }

    /**
     * Aplica el CSS global a una Scene si aún no fue añadido.
     */
    private static void applyCss(Scene scene) {
        java.net.URL cssUrl = SceneManager.class.getResource(CSS_PATH);
        if (cssUrl != null) {
            String css = cssUrl.toExternalForm();
            if (!scene.getStylesheets().contains(css)) {
                scene.getStylesheets().add(css);
            }
        }
    }
}
