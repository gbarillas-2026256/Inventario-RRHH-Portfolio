package org.gbarillas.inventariorrhh.controller;

import java.io.IOException;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.RotateTransition;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.transform.Rotate;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.ShiftAttendant;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.security.Sesion;
import org.gbarillas.inventariorrhh.util.Alertas;
import org.gbarillas.inventariorrhh.util.DatosPrueba;
import org.gbarillas.inventariorrhh.util.Errores;
import org.gbarillas.inventariorrhh.util.SceneManager;
import org.gbarillas.inventariorrhh.util.ThemeManager;

/**
 * Controller de la pantalla principal (principal.fxml).
 *
 * Cambio de diseño v2: La navegación se realiza mediante un sidebar
 * con Buttons en lugar de un MenuBar con MenuItems.
 *
 * Los métodos de navegación (onRegistrarVisita, onBuscarVisitas, etc.)
 * se mantienen exactamente iguales — solo cambia el tipo de componente
 * que los dispara.
 *
 * La restricción de rol sigue funcionando: el panel de Administración
 * (pnlAdministracion, un VBox) se oculta para operadores.
 */
public class PrincipalController {

    // ── Labels de información ──
    @FXML private Label lblWelcome;
    @FXML private Label lblAttendant;
    @FXML private Label lblBannerWelcome;
    @FXML private Label lblBannerRole;

    // ── Imágenes para binding responsivo y animación ──
    @FXML private ImageView imgEscudo;
    @FXML private ImageView imgBandera;
    @FXML private StackPane bannerPane;

    // ── Botones del sidebar ──
    @FXML private Button btnRegistrarVisita;
    @FXML private Button btnBuscarVisitas;
    @FXML private Button btnInventarioMensual;
    @FXML private Button btnBienesPatrimoniales;
    @FXML private Button btnReportes;
    @FXML private Button btnCalendario;
    @FXML private Button btnCompras;
    @FXML private Button btnNotificaciones;
    @FXML private Button btnGestionUsuarios;

    // ── Panel de administración (se oculta para OPERATOR) ──
    @FXML private VBox pnlAdministracion;

    // ── Botón flotante de Configuraciones ──
    @FXML private Button btnConfiguracion;

    @FXML
    private void initialize() {
        btnConfiguracion.setTooltip(new Tooltip("Configuraciones"));

        UserSession session = Sesion.get().getUserSession();
        ShiftAttendant attendant = Sesion.get().getShiftAttendant();

        if (session == null) {
            Alertas.error("Sesion requerida", "No hay una sesion activa. Vuelva a iniciar sesion.");
            javafx.application.Platform.runLater(() -> {
                if (lblWelcome.getScene() != null
                        && lblWelcome.getScene().getWindow() instanceof Stage stage) {
                    SceneManager.switchScene(stage, "login.fxml", "Iniciar sesion");
                }
            });
            return;
        }

        // Tarjeta de usuario en sidebar
        lblWelcome.setText(session.getUsername());
        lblAttendant.setText(session.isMasked() ? "MODO DE PRUEBA" : session.getRole().getDatabaseValue());

        // Banner de bienvenida
        lblBannerWelcome.setText("Bienvenido/a, " + session.getUsername());

        if (session.isMasked()) {
            lblBannerRole.setText("Modo de prueba: los datos y valores están ocultos.");
        } else if (attendant != null) {
            lblBannerRole.setText("Atendiendo turno: " + attendant.getFullName()
                    + " — Dirección de Recursos Humanos");
        }

        // Restricción por rol: Solo ENCARGADO y DESARROLLADOR ven Administración
        if (session.getRole() == Role.OPERATOR) {
            pnlAdministracion.setVisible(false);
            pnlAdministracion.setManaged(false);
        }

        // ── Animación 3D: escudo gira sobre su propio eje Y (como trompo) ──
        RotateTransition spin = new RotateTransition(Duration.seconds(5), imgEscudo);
        spin.setByAngle(360);
        spin.setCycleCount(Animation.INDEFINITE);
        spin.setInterpolator(Interpolator.LINEAR);
        spin.setAxis(Rotate.Y_AXIS);
        spin.play();

        // ── Binding responsivo: bandera cubre 100% del banner ──
        imgBandera.fitWidthProperty().bind(bannerPane.widthProperty());
        imgBandera.fitHeightProperty().bind(bannerPane.heightProperty());
        imgBandera.setPreserveRatio(false);
    }

    // ══════════════════ NAVEGACIÓN (mismos métodos, misma lógica) ══════════════════

    @FXML
    private void onRegistrarVisita(ActionEvent event) {
        Stage stage = (Stage) lblWelcome.getScene().getWindow();
        SceneManager.switchScene(stage, "registro_visita.fxml", "Registrar Visita — Inventario RR.HH.");
    }

    @FXML
    private void onBuscarVisitas(ActionEvent event) {
        Stage stage = (Stage) lblWelcome.getScene().getWindow();
        SceneManager.switchScene(stage, "buscar_visitas.fxml", "Búsqueda y Consulta de Visitas — Inventario RR.HH.");
    }

    @FXML
    private void onInventarioMensual(ActionEvent event) {
        Stage stage = (Stage) lblWelcome.getScene().getWindow();
        SceneManager.switchScene(stage, "inventario.fxml", "Control de Inventario y Kardex — Recursos Humanos");
    }

    @FXML
    private void onBienesPatrimoniales(ActionEvent event) {
        Stage stage = (Stage) lblWelcome.getScene().getWindow();
        SceneManager.switchScene(stage, "bienes.fxml", "Resguardo de Bienes Patrimoniales — Recursos Humanos");
    }

    @FXML
    private void onReportes(ActionEvent event) {
        Stage stage = (Stage) lblWelcome.getScene().getWindow();
        SceneManager.switchScene(stage, "reportes.fxml", "Gestión y Auditoría de Reportes — Recursos Humanos");
    }

    @FXML
    private void onCalendario(ActionEvent event) {
        Stage stage = (Stage) lblWelcome.getScene().getWindow();
        SceneManager.switchScene(stage, "calendario.fxml", "Calendario Institucional — Recursos Humanos");
    }

    @FXML
    private void onCompras(ActionEvent event) {
        Stage stage = (Stage) lblWelcome.getScene().getWindow();
        SceneManager.switchScene(stage, "compras.fxml", "Compras, Ingresos y Devoluciones - Inventario RR.HH.");
    }

    @FXML
    private void onNotificaciones(ActionEvent event) {
        Stage stage = (Stage) lblWelcome.getScene().getWindow();
        SceneManager.switchScene(stage, "notificaciones.fxml", "Notificaciones — Inventario RR.HH.");
    }

    @FXML
    private void onGestionUsuarios(ActionEvent event) {
        Stage stage = (Stage) lblWelcome.getScene().getWindow();
        SceneManager.switchScene(stage, "usuarios.fxml", "Gestión de Usuarios — Inventario RR.HH.");
    }

    @FXML
    private void onConfiguracion(ActionEvent event) {
        Window owner = lblWelcome.getScene().getWindow();

        FXMLLoader loader = new FXMLLoader(PrincipalController.class.getResource(
                "/org/gbarillas/inventariorrhh/fxml/settings.fxml"));
        DialogPane pane;
        try {
            pane = loader.load();
        } catch (IOException e) {
            Errores.mostrar("Error", "No se pudo abrir la ventana de Configuraciones", e);
            return;
        }

        SettingsController controller = loader.getController();

        pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Configuraciones — Inventario RR.HH.");
        dialog.initOwner(owner);
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setDialogPane(pane);
        dialog.setResizable(true);

        Button ok = (Button) pane.lookupButton(ButtonType.OK);
        ok.setText("Guardar cambios");
        ok.getStyleClass().add("btn-primary");

        Button cancel = (Button) pane.lookupButton(ButtonType.CANCEL);
        cancel.setText("Cancelar");
        cancel.getStyleClass().add("btn-secondary");

        ThemeManager.applyTheme(pane);

        dialog.setResultConverter(buttonType -> {
            if (buttonType == ButtonType.OK) {
                return controller.guardarCambios() ? ButtonType.OK : null;
            }
            return buttonType;
        });

        dialog.setOnHidden(e -> {
            if (dialog.getResult() != ButtonType.OK) {
                controller.revertirTema();
            }
        });

        dialog.showAndWait();
    }

    @FXML
    private void onCerrarSesion(ActionEvent event) {
        boolean confirmar = Alertas.confirmar(
                "Cerrar sesión",
                "¿Está seguro que desea cerrar sesión?");

        if (confirmar) {
            Sesion.get().clear();
            Stage stage = (Stage) lblWelcome.getScene().getWindow();
            SceneManager.switchScene(stage, "login.fxml", "Iniciar Sesión");
        }
    }
}
