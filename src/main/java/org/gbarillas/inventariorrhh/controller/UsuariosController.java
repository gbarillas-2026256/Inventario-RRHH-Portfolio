package org.gbarillas.inventariorrhh.controller;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.PersonalAtencionItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.model.UserSummary;
import org.gbarillas.inventariorrhh.security.PasswordHasher;
import org.gbarillas.inventariorrhh.security.Sesion;
import org.gbarillas.inventariorrhh.service.UserService;
import org.gbarillas.inventariorrhh.service.UserService.ValidationException;
import org.gbarillas.inventariorrhh.util.Alertas;
import org.gbarillas.inventariorrhh.util.DatosPrueba;
import org.gbarillas.inventariorrhh.util.Errores;
import org.gbarillas.inventariorrhh.util.SceneManager;
import org.gbarillas.inventariorrhh.util.Tareas;

/**
 * Controller de la pantalla de Gestión de Usuarios y Personal de Ventanilla (usuarios.fxml).
 */
public class UsuariosController {

    @FXML private BorderPane rootPane;

    @FXML private TextField txtFullName;
    @FXML private TextField txtUsername;
    @FXML private PasswordField pwdPassword;
    @FXML private ComboBox<Role> cmbRole;
    @FXML private CheckBox chkActive;

    @FXML private Button btnGuardar;
    @FXML private Button btnActualizar;
    @FXML private Button btnCambiarEstado;
    @FXML private Button btnEliminar;
    @FXML private Label lblStatus;

    @FXML private TableView<UserSummary> tableUsers;
    @FXML private TableColumn<UserSummary, String> colUser;
    @FXML private TableColumn<UserSummary, String> colFullName;
    @FXML private TableColumn<UserSummary, String> colRole;
    @FXML private TableColumn<UserSummary, String> colStatus;

    @FXML private TextField txtNombrePersona;
    @FXML private Label lblPersonaSeleccionada;
    @FXML private Button btnGuardarPersona;
    @FXML private Button btnActualizarPersona;
    @FXML private Button btnCambiarEstadoPersona;

    @FXML private TableView<PersonalAtencionItem> tablePersonal;
    @FXML private TableColumn<PersonalAtencionItem, String> colPerId;
    @FXML private TableColumn<PersonalAtencionItem, String> colPerNombre;
    @FXML private TableColumn<PersonalAtencionItem, String> colPerEstado;
    @FXML private TableColumn<PersonalAtencionItem, String> colPerCuenta;

    private UserService userService;
    private UserSession currentSession;

    @FXML
    private void initialize() {
        currentSession = Sesion.get().getUserSession();

        if (currentSession == null ||
                (currentSession.getRole() != Role.MANAGER && currentSession.getRole() != Role.DEVELOPER)) {
            Alertas.error("Acceso Denegado", "Esta sección es exclusiva para el Encargado o Desarrollador.");
            return;
        }

        try {
            Db db = new Db(AppConfig.load());
            this.userService = new UserService(db, new PasswordHasher());
        } catch (RuntimeException ex) {
            Errores.mostrar("Error de configuración", "Inicializar Gestión de Usuarios", ex);
            return;
        }

        configurarTablas();
        cargarTabla();
        cargarPersonalAtencion();
    }

    private void configurarTablas() {
        cmbRole.setItems(FXCollections.observableArrayList(Role.values()));

        colUser.setCellValueFactory(cell -> new SimpleStringProperty(
                DatosPrueba.texto(cell.getValue().getUsername(), currentSession)));
        colFullName.setCellValueFactory(cell -> new SimpleStringProperty(
                DatosPrueba.texto(cell.getValue().getFullName(), currentSession)));
        colRole.setCellValueFactory(cell -> new SimpleStringProperty(
                DatosPrueba.texto(cell.getValue().getRole().getDatabaseValue(), currentSession)));
        colStatus.setCellValueFactory(cell -> new SimpleStringProperty(
                DatosPrueba.texto(cell.getValue().getStatusDescription(), currentSession)));

        colStatus.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    if (item.equalsIgnoreCase("Activo")) {
                        setStyle("-fx-background-color: #c8e6c9; -fx-text-fill: #1b5e20; -fx-font-weight: bold; -fx-alignment: CENTER;");
                    } else {
                        setStyle("-fx-background-color: #ffcdd2; -fx-text-fill: #b71c1c; -fx-font-weight: bold; -fx-alignment: CENTER;");
                    }
                }
            }
        });

        tableUsers.setPlaceholder(new Label("No hay usuarios registrados."));

        tableUsers.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, selected) -> {
            if (selected == null) return;

            txtFullName.setText(selected.getFullName());
            txtFullName.setDisable(true);
            txtUsername.setText(selected.getUsername());
            cmbRole.setValue(selected.getRole());
            chkActive.setSelected(selected.isActive());
            pwdPassword.clear();

            btnCambiarEstado.setText(selected.isActive() ? "Desactivar Cuenta" : "Activar Cuenta");
            btnCambiarEstado.setStyle(selected.isActive() ?
                    "-fx-background-color: #c62828; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;" :
                    "-fx-background-color: #2e7d32; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
            lblStatus.setText("Editando usuario: " + selected.getUsername());
            aplicarEstado(lblStatus, "state-info");
        });

        colPerId.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.numero(c.getValue().getIdPersona(), currentSession)));
        colPerNombre.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getNombreCompleto(), currentSession)));
        colPerEstado.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getEstadoDescripcion(), currentSession)));
        colPerCuenta.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getCuentaDescripcion(), currentSession)));

        colPerEstado.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    if (item.equalsIgnoreCase("Activo")) {
                        setStyle("-fx-background-color: #c8e6c9; -fx-text-fill: #1b5e20; -fx-font-weight: bold; -fx-alignment: CENTER;");
                    } else {
                        setStyle("-fx-background-color: #ffcdd2; -fx-text-fill: #b71c1c; -fx-font-weight: bold; -fx-alignment: CENTER;");
                    }
                }
            }
        });

        tablePersonal.setPlaceholder(new Label("No hay personal registrado en el catálogo."));

        btnActualizarPersona.setDisable(true);
        btnCambiarEstadoPersona.setDisable(true);

        tablePersonal.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, selected) -> {
            if (selected != null) {
                txtNombrePersona.setText(selected.getNombreCompleto());
                lblPersonaSeleccionada.setText("Seleccionado: #"
                        + DatosPrueba.numero(selected.getIdPersona(), currentSession) + " · "
                        + DatosPrueba.texto(selected.getNombreCompleto(), currentSession));
                btnGuardarPersona.setDisable(true);
                btnActualizarPersona.setDisable(false);
                btnCambiarEstadoPersona.setDisable(false);

                if (selected.isActivo()) {
                    btnCambiarEstadoPersona.setText("🚫 Desactivar");
                    btnCambiarEstadoPersona.setStyle("-fx-background-color: #c62828; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
                } else {
                    btnCambiarEstadoPersona.setText("✔ Activar");
                    btnCambiarEstadoPersona.setStyle("-fx-background-color: #2e7d32; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
                }
            } else {
                onLimpiarPersona(null);
            }
        });
    }

    private boolean esEnmascarado() {
        return currentSession != null && currentSession.isMasked();
    }

    private void cargarTabla() {
        if (esEnmascarado()) {
            tableUsers.setItems(FXCollections.observableArrayList());
            tableUsers.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            return;
        }
        Tareas.ejecutarCompartido(
                rootPane,
                "Cargar lista de usuarios",
                () -> userService.listarUsuarios(currentSession),
                usuarios -> tableUsers.setItems(FXCollections.observableArrayList(usuarios)),
                error -> Errores.mostrar("Error al cargar usuarios", "Listar usuarios", error)
        );
    }

    @FXML
    private void onRefrescarUsuarios(ActionEvent event) {
        cargarTabla();
    }

    @FXML
    private void onGuardarNuevo(ActionEvent event) {
        lblStatus.setText("");

        String fullName = txtFullName.getText();
        String username = txtUsername.getText();
        String password = pwdPassword.getText();
        Role role = cmbRole.getValue();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Crear usuario",
                () -> userService.crearUsuario(currentSession, fullName, username, password, role),
                id -> {
                    String mensaje = esEnmascarado()
                            ? "Usuario creado exitosamente."
                            : "Usuario '" + username.strip() + "' creado exitosamente.";
                    Alertas.info("Éxito", mensaje);
                    onLimpiarCampos(null);
                    cargarTabla();
                    cargarPersonalAtencion();
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        lblStatus.setText(ve.getMessage());
                        aplicarEstado(lblStatus, "state-danger");
                    } else {
                        Errores.mostrar("Error de Base de Datos", "Crear usuario", error);
                    }
                }
        );
    }

    @FXML
    private void onActualizar(ActionEvent event) {
        lblStatus.setText("");
        UserSummary selected = tableUsers.getSelectionModel().getSelectedItem();

        if (selected == null) {
            Alertas.info("Selección requerida", "Seleccione un usuario de la tabla para actualizar.");
            return;
        }

        int targetId = selected.getIdUser();
        String username = txtUsername.getText();
        Role role = cmbRole.getValue();
        String password = pwdPassword.getText();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Actualizar usuario",
                () -> {
                    userService.actualizarUsuario(currentSession, targetId, username, role, password);
                    return null;
                },
                ignored -> {
                    Alertas.info("Éxito", "Usuario actualizado correctamente.");
                    onLimpiarCampos(null);
                    cargarTabla();
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        lblStatus.setText(ve.getMessage());
                        aplicarEstado(lblStatus, "state-danger");
                    } else {
                        Errores.mostrar("Error de Base de Datos", "Actualizar usuario", error);
                    }
                }
        );
    }

    @FXML
    private void onCambiarEstado(ActionEvent event) {
        lblStatus.setText("");
        UserSummary selected = tableUsers.getSelectionModel().getSelectedItem();

        if (selected == null) {
            Alertas.info("Selección requerida", "Seleccione un usuario de la tabla.");
            return;
        }

        boolean nuevoEstado = !selected.isActive();
        String accion = nuevoEstado ? "activar" : "desactivar";

        boolean confirmar = Alertas.confirmar(
                "Confirmar acción",
                "¿Está seguro que desea " + accion + " la cuenta de '" + selected.getUsername() + "'?"
        );
        if (!confirmar) return;

        int targetId = selected.getIdUser();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Cambiar estado de usuario",
                () -> {
                    userService.cambiarEstadoUsuario(currentSession, targetId, nuevoEstado);
                    return null;
                },
                ignored -> {
                    Alertas.info("Éxito", "La cuenta fue " + (nuevoEstado ? "activada" : "desactivada") + " correctamente.");
                    onLimpiarCampos(null);
                    cargarTabla();
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        lblStatus.setText(ve.getMessage());
                        aplicarEstado(lblStatus, "state-danger");
                    } else {
                        Errores.mostrar("Error de Base de Datos", "Cambiar estado de usuario", error);
                    }
                }
        );
    }

    @FXML
    private void onEliminar(ActionEvent event) {
        lblStatus.setText("");
        UserSummary selected = tableUsers.getSelectionModel().getSelectedItem();

        if (selected == null) {
            Alertas.info("Seleccion requerida", "Seleccione un usuario de la tabla.");
            return;
        }

        if (selected.getIdUser() == currentSession.getIdUser()) {
            Alertas.info("Accion no permitida", "No puede eliminar su propia cuenta de administrador.");
            return;
        }

        boolean confirmar = Alertas.confirmar(
                "Confirmar eliminacion",
                "\u00BFEst\u00E1 seguro de eliminar definitivamente la cuenta de '" + selected.getUsername() + "'?"
        );
        if (!confirmar) return;

        int targetId = selected.getIdUser();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Eliminar usuario",
                () -> {
                    userService.eliminarUsuario(currentSession, targetId);
                    return null;
                },
                ignored -> {
                    Alertas.info("Exito", "La cuenta fue eliminada definitivamente.");
                    onLimpiarCampos(null);
                    cargarTabla();
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        lblStatus.setText(ve.getMessage());
                        aplicarEstado(lblStatus, "state-danger");
                    } else {
                        Errores.mostrar("Error de Base de Datos", "Eliminar usuario", error);
                    }
                }
        );
    }

    @FXML
    private void onLimpiarCampos(ActionEvent event) {
        tableUsers.getSelectionModel().clearSelection();
        txtFullName.clear();
        txtFullName.setDisable(false);
        txtUsername.clear();
        pwdPassword.clear();
        cmbRole.getSelectionModel().clearSelection();
        chkActive.setSelected(true);
        btnCambiarEstado.setText("Desactivar Cuenta");
        btnCambiarEstado.setStyle("-fx-background-color: #c62828; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
        lblStatus.setText("");
    }

    private void cargarPersonalAtencion() {
        if (esEnmascarado()) {
            tablePersonal.setItems(FXCollections.observableArrayList());
            tablePersonal.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            return;
        }
        Tareas.ejecutarCompartido(
                rootPane,
                "Cargar personal de atención",
                () -> userService.listarTodoPersonalAtencion(currentSession),
                personal -> tablePersonal.setItems(FXCollections.observableArrayList(personal)),
                error -> Errores.mostrar("Error al cargar personal", "Listar personal de atención", error)
        );
    }

    @FXML
    private void onRefrescarPersonal(ActionEvent event) {
        cargarPersonalAtencion();
    }

    @FXML
    private void onGuardarPersona(ActionEvent event) {
        String nombre = txtNombrePersona.getText();
        if (nombre == null || nombre.isBlank()) {
            Alertas.info("Nombre requerido", "Ingrese el nombre completo de la persona a agregar al catálogo.");
            txtNombrePersona.requestFocus();
            return;
        }

        Tareas.ejecutarExclusivo(
                rootPane,
                "Registrar personal de atención",
                () -> userService.crearPersonalAtencion(currentSession, nombre),
                nuevaId -> {
                    String mensaje = esEnmascarado()
                            ? "✔ Se agregó la persona al catálogo de ventanilla."
                            : "✔ Se agregó a '" + nombre.strip() + "' con ID #" + nuevaId
                                    + " al catálogo de ventanilla.";
                    Alertas.info("Persona Registrada", mensaje);
                    onLimpiarPersona(null);
                    cargarPersonalAtencion();
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.info("Validación", ve.getMessage());
                    } else {
                        Errores.mostrar("Error en Base de Datos", "Crear personal de atención", error);
                    }
                }
        );
    }

    @FXML
    private void onActualizarPersona(ActionEvent event) {
        PersonalAtencionItem selected = tablePersonal.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Alertas.info("Selección requerida", "Seleccione una persona de la tabla para actualizar.");
            return;
        }

        String nuevoNombre = txtNombrePersona.getText();
        if (nuevoNombre == null || nuevoNombre.isBlank()) {
            Alertas.info("Nombre requerido", "El nombre completo no puede quedar en blanco.");
            txtNombrePersona.requestFocus();
            return;
        }

        int idPersona = selected.getIdPersona();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Actualizar personal de atención",
                () -> {
                    userService.actualizarPersonalAtencion(currentSession, idPersona, nuevoNombre);
                    return null;
                },
                ignored -> {
                    Alertas.info("Personal Actualizado", "✔ Se actualizó el nombre a '" + nuevoNombre.strip() + "'.");
                    onLimpiarPersona(null);
                    cargarPersonalAtencion();
                    cargarTabla();
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.info("Validación", ve.getMessage());
                    } else {
                        Errores.mostrar("Error en Base de Datos", "Actualizar personal de atención", error);
                    }
                }
        );
    }

    @FXML
    private void onCambiarEstadoPersona(ActionEvent event) {
        PersonalAtencionItem selected = tablePersonal.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Alertas.info("Selección requerida", "Seleccione una persona de la tabla.");
            return;
        }

        boolean nuevoEstado = !selected.isActivo();
        String accion = nuevoEstado ? "reactivar" : "desactivar";

        boolean ok = Alertas.confirmar(
                "Confirmar cambio de estado",
                "¿Desea " + accion + " a '" + selected.getNombreCompleto() + "' del catálogo de ventanilla?"
        );
        if (!ok) return;

        int idPersona = selected.getIdPersona();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Cambiar estado de personal",
                () -> {
                    userService.cambiarEstadoPersonalAtencion(currentSession, idPersona, nuevoEstado);
                    return null;
                },
                ignored -> {
                    Alertas.info("Estado Actualizado", "✔ La persona ha sido " + (nuevoEstado ? "reactivada" : "desactivada") + " exitosamente.");
                    onLimpiarPersona(null);
                    cargarPersonalAtencion();
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.info("Validación", ve.getMessage());
                    } else {
                        Errores.mostrar("Error en Base de Datos", "Cambiar estado de personal", error);
                    }
                }
        );
    }

    @FXML
    private void onLimpiarPersona(ActionEvent event) {
        tablePersonal.getSelectionModel().clearSelection();
        txtNombrePersona.clear();
        lblPersonaSeleccionada.setText("Nueva persona");
        btnGuardarPersona.setDisable(false);
        btnActualizarPersona.setDisable(true);
        btnCambiarEstadoPersona.setDisable(true);
    }

    private static void aplicarEstado(Label label, String clase) {
        label.getStyleClass().removeAll("state-success", "state-danger", "state-warning", "state-info");
        label.getStyleClass().add(clase);
    }

    @FXML
    private void onVolver(ActionEvent event) {
        Stage stage = (Stage) txtUsername.getScene().getWindow();
        SceneManager.switchScene(stage, "principal.fxml", "Inventario RR.HH. — Congreso de la República");
    }
}
