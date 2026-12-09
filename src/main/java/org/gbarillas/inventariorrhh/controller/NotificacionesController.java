package org.gbarillas.inventariorrhh.controller;

import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.NotificacionItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.security.Sesion;
import org.gbarillas.inventariorrhh.service.InventarioService;
import org.gbarillas.inventariorrhh.service.InventarioService.ValidationException;
import org.gbarillas.inventariorrhh.util.Alertas;
import org.gbarillas.inventariorrhh.util.DatosPrueba;
import org.gbarillas.inventariorrhh.util.Errores;
import org.gbarillas.inventariorrhh.util.SceneManager;
import org.gbarillas.inventariorrhh.util.Tareas;

/**
 * Pantalla independiente de notificaciones del sistema.
 *
 * Solo ENCARGADO y DESARROLLADOR pueden verla. Permite revisar el desglose
 * de movimientos de cada solicitud de eliminación, marcar la notificación
 * como leída, ocultarla y confirmar la eliminación definitiva del historial
 * y del material.
 */
public class NotificacionesController {

    private static final DateTimeFormatter FMT_FECHA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    @FXML private BorderPane rootPane;
    @FXML private Label lblUsuarioHeader;
    @FXML private Label lblPendientes;
    @FXML private Label lblTotal;
    @FXML private TableView<NotificacionItem> tableNotificaciones;
    @FXML private TableColumn<NotificacionItem, String> colFecha;
    @FXML private TableColumn<NotificacionItem, String> colSolicitadoPor;
    @FXML private TableColumn<NotificacionItem, String> colMaterial;
    @FXML private TableColumn<NotificacionItem, String> colCodigo;
    @FXML private TableColumn<NotificacionItem, String> colEstado;
    @FXML private TableColumn<NotificacionItem, String> colHistorial;
    @FXML private TextArea txtDetalleNotificacion;
    @FXML private Button btnMarcarLeida;
    @FXML private Button btnEliminarNotificacion;
    @FXML private Button btnEliminarHistorial;

    private InventarioService inventarioService;
    private UserSession currentSession;

    @FXML
    private void initialize() {
        currentSession = Sesion.get().getUserSession();

        if (currentSession == null) {
            Alertas.error("Sesión requerida", "No hay una sesión activa. Vuelva a iniciar sesión.");
            Platform.runLater(() -> {
                Stage stage = (Stage) rootPane.getScene().getWindow();
                SceneManager.switchScene(stage, "login.fxml", "Iniciar Sesión");
            });
            return;
        }

        if (currentSession.getRole() != Role.MANAGER && currentSession.getRole() != Role.DEVELOPER) {
            Alertas.error("Acceso denegado", "Solo el ENCARGADO o DESARROLLADOR puede ver las notificaciones.");
            Platform.runLater(() -> {
                Stage stage = (Stage) rootPane.getScene().getWindow();
                SceneManager.switchScene(stage, "principal.fxml", "Menú Principal — Inventario RR.HH.");
            });
            return;
        }

        lblUsuarioHeader.setText("Usuario: " + currentSession.getUsername()
                + " (" + currentSession.getRole().getDatabaseValue() + ")"
                + DatosPrueba.sufijoModoPrueba(currentSession));

        try {
            Db db = new Db(AppConfig.load());
            this.inventarioService = new InventarioService(db);
        } catch (RuntimeException ex) {
            Errores.mostrar("Error de configuración", "Inicializar Notificaciones", ex);
            return;
        }

        configurarTabla();
        cargarNotificaciones();
    }

    private void configurarTabla() {
        colFecha.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getFechaEvento() != null
                        ? c.getValue().getFechaEvento().format(FMT_FECHA_HORA) : null, currentSession)));
        colSolicitadoPor.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getNombrePersonaElimino() + " ("
                        + c.getValue().getUsuarioElimino() + " · "
                        + c.getValue().getRolUsuarioElimino() + ")", currentSession)));
        colMaterial.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getNombreMaterialEliminado(), currentSession)));
        colCodigo.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getIdMaterialEliminado(), currentSession)));
        colEstado.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(estadoNotificacion(c.getValue()), currentSession)));
        colHistorial.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(estadoHistorial(c.getValue()), currentSession)));

        tableNotificaciones.setPlaceholder(new Label(esEnmascarado()
                ? DatosPrueba.TEXTO_DATOS_OCULTOS
                : "No hay notificaciones para su rol."));

        btnMarcarLeida.setDisable(true);
        btnEliminarNotificacion.setDisable(true);
        btnEliminarHistorial.setDisable(true);

        tableNotificaciones.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldSel, item) -> actualizarDetalle(item));
    }

    private String estadoNotificacion(NotificacionItem item) {
        if (item.isHistorialBorrado()) {
            return "🧹 Historial eliminado";
        }
        return item.isLeido() ? "✔ Leída" : "🔴 Pendiente";
    }

    private String estadoHistorial(NotificacionItem item) {
        if (item.isHistorialBorrado()) {
            return "Eliminado"
                    + (item.getFechaHistorialBorrado() != null
                            ? " el " + item.getFechaHistorialBorrado().format(FMT_FECHA_HORA)
                            : "");
        }
        return "Conservado (pendiente)";
    }

    private void cargarNotificaciones() {
        if (esEnmascarado()) {
            tableNotificaciones.setItems(FXCollections.observableArrayList());
            lblPendientes.setText("Pendientes: " + DatosPrueba.MASCARA);
            lblTotal.setText("Total: " + DatosPrueba.MASCARA);
            tableNotificaciones.getSelectionModel().clearSelection();
            actualizarDetalle(null);
            return;
        }
        Tareas.ejecutarCompartido(
                rootPane,
                "Cargar notificaciones",
                () -> inventarioService.listarNotificaciones(currentSession),
                notificaciones -> {
                    tableNotificaciones.setItems(FXCollections.observableArrayList(notificaciones));
                    long pendientes = notificaciones.stream().filter(n -> !n.isLeido()).count();
                    lblPendientes.setText("Pendientes: " + pendientes);
                    lblTotal.setText("Total: " + notificaciones.size());
                    tableNotificaciones.getSelectionModel().clearSelection();
                    actualizarDetalle(null);
                },
                error -> Errores.mostrar("Error al cargar notificaciones", "Cargar notificaciones", error)
        );
    }

    private boolean esEnmascarado() {
        return currentSession != null && currentSession.isMasked();
    }

    @FXML
    private void onRefrescar(ActionEvent event) {
        cargarNotificaciones();
    }

    @FXML
    private void onMarcarLeida(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        NotificacionItem seleccionada = tableNotificaciones.getSelectionModel().getSelectedItem();
        if (seleccionada == null) {
            Alertas.info("Notificación requerida", "Seleccione una notificación de la tabla.");
            return;
        }

        if (seleccionada.isLeido()) {
            Alertas.info("Notificación leída", "Esta notificación ya fue marcada como leída.");
            return;
        }

        int idNotificacion = seleccionada.getIdNotificacion();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Marcar notificación como leída",
                () -> {
                    inventarioService.marcarNotificacionLeida(currentSession, idNotificacion);
                    return null;
                },
                ignored -> cargarNotificaciones(),
                error -> mostrarErrorNegocio(
                        "No se pudo marcar la notificación",
                        "Marcar notificación como leída",
                        error)
        );
    }

    @FXML
    private void onEliminarNotificacion(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        NotificacionItem seleccionada = tableNotificaciones.getSelectionModel().getSelectedItem();
        if (seleccionada == null) {
            Alertas.info("Notificación requerida", "Seleccione una notificación de la tabla.");
            return;
        }

        boolean ok = Alertas.confirmarSiNo(
                "Eliminar notificación",
                "¿Está seguro de eliminar esta notificación?\n\n"
                        + "Se ocultará del panel. El registro de auditoría se conserva en el sistema."
        );
        if (!ok) {
            return;
        }

        int idNotificacion = seleccionada.getIdNotificacion();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Eliminar notificación",
                () -> {
                    inventarioService.eliminarNotificacion(currentSession, idNotificacion);
                    return null;
                },
                ignored -> {
                    Alertas.info("Notificación eliminada", "La notificación fue ocultada del panel.");
                    cargarNotificaciones();
                },
                error -> mostrarErrorNegocio(
                        "No se pudo eliminar la notificación",
                        "Eliminar notificación",
                        error)
        );
    }

    @FXML
    private void onEliminarHistorial(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        NotificacionItem seleccionada = tableNotificaciones.getSelectionModel().getSelectedItem();
        if (seleccionada == null) {
            Alertas.info("Notificación requerida", "Seleccione una notificación de la tabla.");
            return;
        }

        if (seleccionada.isHistorialBorrado()) {
            Alertas.info("Historial ya eliminado",
                    "El historial de este material ya fue eliminado definitivamente.");
            return;
        }

        boolean ok = Alertas.confirmarSiNo(
                "Eliminar definitivamente el historial del material",
                "¿Está seguro de eliminar definitivamente el historial del material '"
                        + seleccionada.getNombreMaterialEliminado() + "' ("
                        + seleccionada.getIdMaterialEliminado() + ")?\n\n"
                        + "Se borrarán de forma permanente:\n"
                        + "• Kardex y movimientos de stock\n"
                        + "• Líneas de visitas y carnets emitidos\n"
                        + "• Líneas de solicitudes de compra e ingresos\n"
                        + "• Mermas y devoluciones a proveedor\n"
                        + "• El registro del material en el catálogo\n\n"
                        + "Las cabeceras de visitas, solicitudes e ingresos se conservan como documentos administrativos.\n"
                        + "Esta acción no se puede deshacer."
        );
        if (!ok) {
            return;
        }

        String idMaterial = seleccionada.getIdMaterialEliminado();
        String nombreMaterial = seleccionada.getNombreMaterialEliminado();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Eliminar definitivamente el historial del material",
                () -> {
                    inventarioService.eliminarHistorialMaterial(currentSession, idMaterial);
                    return null;
                },
                ignored -> {
                    Alertas.info("Historial eliminado",
                            "✔ El material '" + nombreMaterial
                                    + "' y todo su historial fueron eliminados definitivamente.");
                    cargarNotificaciones();
                },
                error -> mostrarErrorNegocio(
                        "No se pudo eliminar el historial del material",
                        "Eliminar definitivamente el historial del material",
                        error)
        );
    }

    private void actualizarDetalle(NotificacionItem item) {
        if (esEnmascarado()) {
            txtDetalleNotificacion.clear();
            btnMarcarLeida.setDisable(true);
            btnEliminarNotificacion.setDisable(true);
            btnEliminarHistorial.setDisable(true);
            return;
        }
        if (item == null) {
            txtDetalleNotificacion.clear();
            btnMarcarLeida.setDisable(true);
            btnEliminarNotificacion.setDisable(true);
            btnEliminarHistorial.setDisable(true);
            return;
        }

        StringBuilder detalle = new StringBuilder();
        detalle.append("Fecha y hora: ")
                .append(item.getFechaEvento() != null
                        ? item.getFechaEvento().format(FMT_FECHA_HORA)
                        : "—")
                .append('\n');
        detalle.append("Solicitado por: ")
                .append(item.getNombrePersonaElimino())
                .append(" (").append(item.getUsuarioElimino())
                .append(" · ").append(item.getRolUsuarioElimino()).append(")\n");
        detalle.append("Material: ")
                .append(item.getNombreMaterialEliminado())
                .append(" (código ").append(item.getIdMaterialEliminado()).append(")\n");
        detalle.append("Notificación: ").append(estadoNotificacion(item));
        if (item.getFechaLectura() != null) {
            detalle.append(" el ").append(item.getFechaLectura().format(FMT_FECHA_HORA));
        }
        detalle.append('\n');
        detalle.append("Historial del material: ").append(estadoHistorial(item)).append('\n');
        detalle.append('\n').append(item.getDetalle()).append('\n');
        detalle.append("\n--- DESGLOSE DE MOVIMIENTOS ---\n");
        detalle.append(item.getDesgloseMovimientos() != null && !item.getDesgloseMovimientos().isBlank()
                ? item.getDesgloseMovimientos()
                : "Sin desglose disponible (notificación creada antes de v5.9 o material ya eliminado).");

        txtDetalleNotificacion.setText(detalle.toString());
        btnMarcarLeida.setDisable(item.isLeido());
        btnEliminarNotificacion.setDisable(false);
        btnEliminarHistorial.setDisable(item.isHistorialBorrado());
    }

    @FXML
    private void onVolver(ActionEvent event) {
        Stage stage = (Stage) rootPane.getScene().getWindow();
        SceneManager.switchScene(stage, "principal.fxml", "Menú Principal — Inventario RR.HH.");
    }

    private void mostrarErrorNegocio(String titulo, String contexto, Throwable error) {
        if (error instanceof ValidationException ve) {
            Alertas.info("Validación", ve.getMessage());
            return;
        }

        Throwable causa = Errores.unwrap(error);
        if (causa instanceof SQLException sql
                && ("45000".equals(sql.getSQLState()) || sql.getErrorCode() == 1644)) {
            Alertas.info(titulo, sql.getMessage());
        } else {
            Errores.mostrar(titulo, contexto, error);
        }
    }
}
