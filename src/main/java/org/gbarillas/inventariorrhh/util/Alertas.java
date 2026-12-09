package org.gbarillas.inventariorrhh.util;

import java.net.URL;
import java.util.Optional;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Métodos de conveniencia para mostrar alertas institucionales en JavaFX.
 */
public final class Alertas {

    private static final String ALERT_CSS = resolverCss();

    private Alertas() {
    }

    private static String resolverCss() {
        URL url = Alertas.class.getResource("/org/gbarillas/inventariorrhh/styles/AlertStyles.css");
        return url != null ? url.toExternalForm() : null;
    }

    public static void error(String titulo, String mensaje) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Inventario RR.HH. — Error");
        alert.setHeaderText(titulo);
        alert.setContentText(mensaje);
        applyStyle(alert, "congreso-alert-error");
        alert.showAndWait();
    }

    public static void info(String titulo, String mensaje) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Inventario RR.HH. — Información");
        alert.setHeaderText(titulo);
        alert.setContentText(mensaje);
        applyStyle(alert, "congreso-alert-info");
        alert.showAndWait();
    }

    public static boolean confirmar(String titulo, String mensaje) {
        return confirmar(null, titulo, mensaje);
    }

    /**
     * Confirmación con ventana dueña, para que la alerta quede por encima
     * de un diálogo modal (por ejemplo, Configuraciones).
     */
    public static boolean confirmar(Window owner, String titulo, String mensaje) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Inventario RR.HH. — Confirmación");
        alert.setHeaderText(titulo);
        alert.setContentText(mensaje);
        if (owner != null) {
            alert.initOwner(owner);
        }
        applyStyle(alert, "congreso-alert-confirm");
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    /**
     * Confirmación explícita con botones Sí/No. El botón No queda como
     * predeterminado para proteger acciones destructivas como eliminar.
     */
    public static boolean confirmarSiNo(String titulo, String mensaje) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Inventario RR.HH. — Confirmación");
        alert.setHeaderText(titulo);
        alert.setContentText(mensaje);

        ButtonType si = new ButtonType("Sí", ButtonBar.ButtonData.YES);
        ButtonType no = new ButtonType("No", ButtonBar.ButtonData.NO);
        alert.getButtonTypes().setAll(si, no);

        applyStyle(alert, "congreso-alert-confirm");

        Button botonSi = (Button) alert.getDialogPane().lookupButton(si);
        Button botonNo = (Button) alert.getDialogPane().lookupButton(no);
        if (botonSi != null) {
            botonSi.setDefaultButton(false);
        }
        if (botonNo != null) {
            botonNo.setDefaultButton(true);
        }

        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == si;
    }

    private static void applyStyle(Alert alert, String styleClassName) {
        DialogPane dialogPane = alert.getDialogPane();
        if (ALERT_CSS != null) {
            dialogPane.getStylesheets().add(ALERT_CSS);
        }
        ThemeManager.applyDarkTheme(dialogPane);
        dialogPane.getStyleClass().addAll("congreso-dialog", styleClassName);

        if (dialogPane.getScene() != null && dialogPane.getScene().getWindow() instanceof Stage stage) {
            stage.setTitle(alert.getTitle());
        }
    }
}
