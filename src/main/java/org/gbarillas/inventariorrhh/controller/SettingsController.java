package org.gbarillas.inventariorrhh.controller;

import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.security.Sesion;
import org.gbarillas.inventariorrhh.util.Alertas;
import org.gbarillas.inventariorrhh.util.BackupConfigManager;
import org.gbarillas.inventariorrhh.util.ThemeManager;

/**
 * Controller de la ventana de Configuraciones (settings.fxml).
 *
 * Apariencia: visible para todos los roles.
 * Copia de seguridad: visible solo para MANAGER y DEVELOPER.
 *
 * El tema se aplica en caliente; si el usuario cancela, se restaura el
 * tema que tenía al abrir la ventana. La frecuencia solo se guarda al
 * presionar "Guardar cambios".
 */
public class SettingsController {

    @FXML private DialogPane dialogPane;
    @FXML private CheckBox chkModoOscuro;
    @FXML private VBox pnlRespaldo;
    @FXML private Label lblSinPermiso;
    @FXML private RadioButton rbDiario;
    @FXML private RadioButton rbSemanal;
    @FXML private RadioButton rbMensual;
    @FXML private RadioButton rbSinRespaldo;

    private final ToggleGroup grupoRespaldo = new ToggleGroup();

    private boolean temaOscuroInicial;
    private String frecuenciaInicial;
    private boolean puedeConfigurarRespaldo;

    @FXML
    private void initialize() {
        temaOscuroInicial = ThemeManager.isDark();
        chkModoOscuro.setSelected(temaOscuroInicial);

        rbDiario.setToggleGroup(grupoRespaldo);
        rbSemanal.setToggleGroup(grupoRespaldo);
        rbMensual.setToggleGroup(grupoRespaldo);
        rbSinRespaldo.setToggleGroup(grupoRespaldo);

        frecuenciaInicial = BackupConfigManager.getFrequency();
        seleccionarFrecuencia(frecuenciaInicial);

        UserSession sesion = Sesion.get().getUserSession();
        boolean enmascarado = sesion != null && sesion.isMasked();
        boolean rolPermitido = permiteConfigurarRespaldo(sesion);
        puedeConfigurarRespaldo = rolPermitido;

        pnlRespaldo.setVisible(rolPermitido);
        pnlRespaldo.setManaged(rolPermitido);

        boolean mostrarAviso = !rolPermitido || enmascarado;
        lblSinPermiso.setVisible(mostrarAviso);
        lblSinPermiso.setManaged(mostrarAviso);
        if (enmascarado && rolPermitido) {
            lblSinPermiso.setText("Modo de prueba: puede consultar y cambiar la frecuencia del respaldo "
                    + "local. Los datos de la base y las credenciales siguen ocultos.");
        } else if (!rolPermitido) {
            lblSinPermiso.setText("Las opciones de respaldo están reservadas para ENCARGADO y DESARROLLADOR.");
        }

        // Se registra después de fijar el valor inicial para que la carga
        // de la preferencia no dispare el cambio de tema.
        chkModoOscuro.selectedProperty().addListener((obs, anterior, nuevo) -> {
            ThemeManager.setDark(nuevo);
            ThemeManager.refreshOpenWindows();
        });
    }

    /**
     * Indica si el rol de la sesión puede ver y configurar el respaldo local.
     *
     * <p>Las cuentas TESTER enmascaradas también entran cuando su rol es
     * MANAGER o DEVELOPER: el panel solo administra la frecuencia del respaldo
     * y no muestra datos de la base ni credenciales.</p>
     */
    static boolean permiteConfigurarRespaldo(UserSession sesion) {
        return sesion != null
                && (sesion.getRole() == Role.MANAGER || sesion.getRole() == Role.DEVELOPER);
    }

    /**
     * Valida y guarda la frecuencia seleccionada.
     *
     * @return false si el usuario pidió "Sin respaldo" y luego canceló la
     *         confirmación; en ese caso el diálogo debe permanecer abierto.
     */
    public boolean guardarCambios() {
        if (!puedeConfigurarRespaldo) {
            return true;
        }

        String seleccion = frecuenciaSeleccionada();

        if (BackupConfigManager.NONE.equals(seleccion)
                && !BackupConfigManager.NONE.equals(frecuenciaInicial)) {
            Window owner = dialogPane.getScene() != null
                    ? dialogPane.getScene().getWindow()
                    : null;
            boolean confirmar = Alertas.confirmar(
                    owner,
                    "Sin respaldo",
                    "¿Desactivar todos los respaldos automáticos de este equipo?\n\n"
                    + "No se crearán copias de seguridad hasta que vuelvas a activarlas."
            );
            if (!confirmar) {
                return false;
            }
        }

        BackupConfigManager.setFrequency(seleccion);
        frecuenciaInicial = seleccion;
        return true;
    }

    /**
     * Restaura el tema que estaba activo al abrir la ventana.
     */
    public void revertirTema() {
        ThemeManager.setDark(temaOscuroInicial);
        ThemeManager.refreshOpenWindows();
    }

    private void seleccionarFrecuencia(String frecuencia) {
        switch (frecuencia) {
            case BackupConfigManager.WEEKLY -> rbSemanal.setSelected(true);
            case BackupConfigManager.MONTHLY -> rbMensual.setSelected(true);
            case BackupConfigManager.NONE -> rbSinRespaldo.setSelected(true);
            default -> rbDiario.setSelected(true);
        }
    }

    private String frecuenciaSeleccionada() {
        if (rbSemanal.isSelected()) {
            return BackupConfigManager.WEEKLY;
        }
        if (rbMensual.isSelected()) {
            return BackupConfigManager.MONTHLY;
        }
        if (rbSinRespaldo.isSelected()) {
            return BackupConfigManager.NONE;
        }
        return BackupConfigManager.DAILY;
    }
}
