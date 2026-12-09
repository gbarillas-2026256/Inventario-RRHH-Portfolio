package org.gbarillas.inventariorrhh.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.DetalleVisitaItem;
import org.gbarillas.inventariorrhh.model.EmpleadoSugerido;
import org.gbarillas.inventariorrhh.model.MaterialItem;
import org.gbarillas.inventariorrhh.model.ShiftAttendant;
import org.gbarillas.inventariorrhh.model.TipoMovimiento;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.security.Sesion;
import org.gbarillas.inventariorrhh.service.MaterialService;
import org.gbarillas.inventariorrhh.service.TurnoService;
import org.gbarillas.inventariorrhh.service.VisitaService;
import org.gbarillas.inventariorrhh.service.VisitaService.ValidationException;
import org.gbarillas.inventariorrhh.util.Alertas;
import org.gbarillas.inventariorrhh.util.DatosPrueba;
import org.gbarillas.inventariorrhh.util.Errores;
import org.gbarillas.inventariorrhh.util.SceneManager;
import org.gbarillas.inventariorrhh.util.Tareas;

/**
 * Controller de la pantalla de Registro de Visitas y Entregas.
 */
public class RegistroVisitaController {

    private static final String OP_MAT_ENTREGA = "Entrega";
    private static final String OP_MAT_DEVOLUCION = "Devolución";
    private static final String OP_MAT_REPOSICION = "Reposición";

    private static final String OP_CARNET_NUEVO = "Nuevo (Primer carné)";
    private static final String OP_CARNET_CAMBIO_RENGLON = "Cambio de renglón";
    private static final String OP_CARNET_REPOSICION_EXTRAVIO = "Reposición por extravío";
    private static final String OP_CARNET_REPOSICION_ROBO = "Reposición por robo";

    @FXML private BorderPane rootPane;
    @FXML private Label lblAtendiendoHeader;

    @FXML private TextField txtEmpleadoId;
    @FXML private TextField txtRenglon;
    @FXML private TextField txtTelefono;
    @FXML private TextField txtNombre1;
    @FXML private TextField txtNombre2;
    @FXML private TextField txtApellido1;
    @FXML private TextField txtApellido2;
    @FXML private TextField txtUbicacion;
    @FXML private Label lblSugerencia;

    @FXML private ComboBox<MaterialItem> cmbMaterial;
    @FXML private ComboBox<String> cmbOperacionMaterial;
    @FXML private TextField txtCantidadMaterial;
    @FXML private TextField txtObsMaterial;

    @FXML private ComboBox<MaterialItem> cmbMaterialCarnet;
    @FXML private ComboBox<String> cmbTipoEmisionCarnet;
    @FXML private TextField txtCodigoCarnet;
    @FXML private ComboBox<ShiftAttendant> cmbImpresor;
    @FXML private Label lblDenuncia;
    @FXML private TextField txtNumeroDenuncia;
    @FXML private Label lblMotivoDenuncia;
    @FXML private Label lblMotivoInfo;
    @FXML private TextField txtObsCarnet;

    @FXML private TableView<DetalleVisitaItem> tableLineas;
    @FXML private TableColumn<DetalleVisitaItem, String> colCategoria;
    @FXML private TableColumn<DetalleVisitaItem, String> colMat;
    @FXML private TableColumn<DetalleVisitaItem, String> colOperacion;
    @FXML private TableColumn<DetalleVisitaItem, String> colCant;
    @FXML private TableColumn<DetalleVisitaItem, String> colDetalle;
    @FXML private TableColumn<DetalleVisitaItem, String> colObs;
    @FXML private Label lblContadorLineas;

    private VisitaService visitaService;
    private MaterialService materialService;
    private TurnoService turnoService;
    private UserSession currentSession;

    private final ObservableList<DetalleVisitaItem> lineasVisita = FXCollections.observableArrayList();

    // UUID de la visita en curso (idempotencia). Se renueva solo al abrir el formulario, tras registrar
    // con éxito o con "Limpiar"; nunca por llamada ni tras un error, para que un reintento
    // (por ejemplo tras un timeout) no duplique la visita.
    private String uuidVisitaActual = UUID.randomUUID().toString();

    @FXML
    private void initialize() {
        currentSession = Sesion.get().getUserSession();
        if (currentSession == null) {
            Alertas.error("Error de Sesión", "No hay una sesión activa.");
            return;
        }

        ShiftAttendant attendant = Sesion.get().getShiftAttendant();
        if (esEnmascarado()) {
            lblAtendiendoHeader.setText("MODO DE PRUEBA");
        } else if (attendant != null) {
            lblAtendiendoHeader.setText("Atendiendo: " + attendant.getFullName());
        }

        try {
            Db db = new Db(AppConfig.load());
            this.visitaService = new VisitaService(db);
            this.materialService = new MaterialService(db);
            this.turnoService = new TurnoService(db);
        } catch (RuntimeException ex) {
            Errores.mostrar("Error de configuración", "Inicializar Registro de Visita", ex);
            return;
        }

        cmbOperacionMaterial.setItems(FXCollections.observableArrayList(
                OP_MAT_ENTREGA, OP_MAT_DEVOLUCION, OP_MAT_REPOSICION));
        cmbOperacionMaterial.setValue(OP_MAT_ENTREGA);

        cmbTipoEmisionCarnet.setItems(FXCollections.observableArrayList(
                OP_CARNET_NUEVO, OP_CARNET_CAMBIO_RENGLON,
                OP_CARNET_REPOSICION_EXTRAVIO, OP_CARNET_REPOSICION_ROBO));
        cmbTipoEmisionCarnet.setValue(OP_CARNET_NUEVO);

        cmbTipoEmisionCarnet.valueProperty().addListener((obs, oldVal, nuevoTipo) -> actualizarCamposDenuncia(nuevoTipo));
        actualizarCamposDenuncia(OP_CARNET_NUEVO);

        colCategoria.setCellValueFactory(cell -> new SimpleStringProperty(
                DatosPrueba.texto(cell.getValue().getCategoria(), currentSession)));
        colMat.setCellValueFactory(cell -> new SimpleStringProperty(
                DatosPrueba.texto(cell.getValue().getNombreMaterial(), currentSession)));
        colOperacion.setCellValueFactory(cell -> new SimpleStringProperty(
                DatosPrueba.texto(cell.getValue().getOperacionMotivo(), currentSession)));
        colCant.setCellValueFactory(cell -> new SimpleStringProperty(
                DatosPrueba.numero(cell.getValue().getCantidad(), currentSession)));
        colDetalle.setCellValueFactory(cell -> new SimpleStringProperty(
                DatosPrueba.texto(cell.getValue().getDetalleTexto(), currentSession)));
        colObs.setCellValueFactory(cell -> new SimpleStringProperty(
                DatosPrueba.texto(cell.getValue().getObservaciones(), currentSession)));

        tableLineas.setItems(lineasVisita);
        tableLineas.setPlaceholder(new Label("No se han agregado materiales ni carnets a esta visita."));

        cargarMateriales();
        cargarPersonalImpresion();
    }

    private void cargarMateriales() {
        if (esEnmascarado()) {
            cmbMaterial.setItems(FXCollections.observableArrayList());
            cmbMaterialCarnet.setItems(FXCollections.observableArrayList());
            return;
        }
        Tareas.ejecutarCompartido(
                rootPane,
                "Cargar catálogo de materiales",
                () -> materialService.listarMaterialesActivos(currentSession),
                todos -> {
                    List<MaterialItem> regulares = todos.stream().filter(m -> !m.isEsCarnet()).toList();
                    cmbMaterial.setItems(FXCollections.observableArrayList(regulares));

                    List<MaterialItem> carnets = todos.stream().filter(MaterialItem::isEsCarnet).toList();
                    cmbMaterialCarnet.setItems(FXCollections.observableArrayList(carnets));
                    if (!carnets.isEmpty()) {
                        cmbMaterialCarnet.setValue(carnets.get(0));
                    }
                },
                error -> Errores.mostrar("Error al cargar materiales", "Cargar materiales activos", error)
        );
    }

    private void cargarPersonalImpresion() {
        if (esEnmascarado()) {
            cmbImpresor.setItems(FXCollections.observableArrayList());
            return;
        }
        Tareas.ejecutarCompartido(
                rootPane,
                "Cargar catálogo de impresión",
                () -> turnoService.listarPersonalTurno(currentSession),
                personal -> cmbImpresor.setItems(FXCollections.observableArrayList(personal)),
                error -> Errores.mostrar("Error al cargar catálogo de impresión", "Cargar personal de impresión", error)
        );
    }

    private void actualizarCamposDenuncia(String tipoEmision) {
        boolean requiereDenuncia = OP_CARNET_REPOSICION_EXTRAVIO.equals(tipoEmision)
                || OP_CARNET_REPOSICION_ROBO.equals(tipoEmision);

        lblDenuncia.setVisible(requiereDenuncia);
        lblDenuncia.setManaged(requiereDenuncia);
        txtNumeroDenuncia.setVisible(requiereDenuncia);
        txtNumeroDenuncia.setManaged(requiereDenuncia);
        lblMotivoDenuncia.setVisible(requiereDenuncia);
        lblMotivoDenuncia.setManaged(requiereDenuncia);
        lblMotivoInfo.setVisible(requiereDenuncia);
        lblMotivoInfo.setManaged(requiereDenuncia);

        if (requiereDenuncia) {
            String motivo = OP_CARNET_REPOSICION_EXTRAVIO.equals(tipoEmision) ? "EXTRAVÍO" : "ROBO";
            lblMotivoInfo.setText(motivo);
        }
    }

    @FXML
    private void onBuscarSugerencia(ActionEvent event) {
        lblSugerencia.setText("");
        if (esEnmascarado()) {
            lblSugerencia.setText("Los datos históricos no están disponibles en el modo de prueba.");
            lblSugerencia.getStyleClass().removeAll("state-success", "state-warning");
            lblSugerencia.getStyleClass().add("state-warning");
            return;
        }
        String idEmp = txtEmpleadoId.getText();

        if (idEmp == null || idEmp.isBlank()) {
            lblSugerencia.setText("Ingrese un ID para buscar.");
            return;
        }

        String idBuscar = idEmp.strip();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Buscar sugerencia de empleado",
                () -> visitaService.buscarSugerenciaEmpleado(idBuscar, currentSession),
                sugerido -> {
                    lblSugerencia.getStyleClass().removeAll("state-success", "state-warning");
                    if (sugerido.isPresent()) {
                        EmpleadoSugerido emp = sugerido.get();
                        txtNombre1.setText(emp.getNombre1());
                        txtNombre2.setText(emp.getNombre2() != null ? emp.getNombre2() : "");
                        txtApellido1.setText(emp.getApellido1());
                        txtApellido2.setText(emp.getApellido2() != null ? emp.getApellido2() : "");
                        txtUbicacion.setText(emp.getUbicacionFisica());
                        txtTelefono.setText(emp.getTelefono() != null ? emp.getTelefono() : "");
                        lblSugerencia.setText("✔ Datos autocompletados de visita anterior.");
                        lblSugerencia.getStyleClass().add("state-success");
                    } else {
                        lblSugerencia.setText("Nuevo empleado (sin visitas previas registradas).");
                        lblSugerencia.getStyleClass().add("state-warning");
                    }
                },
                error -> Errores.mostrar("Error al buscar empleado", "Buscar sugerencia de empleado", error)
        );
    }

    @FXML
    private void onAgregarMaterial(ActionEvent event) {
        MaterialItem material = cmbMaterial.getValue();
        if (material == null) {
            Alertas.info("Material requerido", "Seleccione un material de la lista.");
            return;
        }

        String operacion = cmbOperacionMaterial.getValue();
        if (operacion == null) {
            Alertas.info("Operación requerida", "Seleccione una operación (Entrega, Devolución o Reposición).");
            return;
        }

        int cantidad;
        try {
            cantidad = Integer.parseInt(txtCantidadMaterial.getText().strip());
            if (cantidad <= 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            Alertas.info("Cantidad inválida", "La cantidad debe ser un número entero mayor a 0.");
            return;
        }

        TipoMovimiento tipoDb;
        String operacionMotivo;
        String obsExtra = "";

        switch (operacion) {
            case OP_MAT_ENTREGA:
                tipoDb = TipoMovimiento.ENTREGA;
                operacionMotivo = "Entrega";
                break;
            case OP_MAT_DEVOLUCION:
                tipoDb = TipoMovimiento.DEVOLUCION_EMPLEADO;
                operacionMotivo = "Devolución";
                break;
            case OP_MAT_REPOSICION:
                tipoDb = TipoMovimiento.ENTREGA;
                operacionMotivo = "Reposición";
                obsExtra = "[Reposición de material] ";
                break;
            default:
                Alertas.error("Error interno", "Operación no reconocida: " + operacion);
                return;
        }

        if (tipoDb == TipoMovimiento.ENTREGA && cantidad > material.getStock()) {
            String mensaje = esEnmascarado()
                    ? "No hay existencias suficientes para el material seleccionado."
                    : "El stock disponible para '" + material.getNombreMaterial()
                            + "' es de " + material.getStock() + " unidad(es).";
            Alertas.info("Existencias insuficientes", mensaje);
            return;
        }

        String obs = txtObsMaterial.getText();
        String observaciones = obsExtra + ((obs != null && !obs.isBlank()) ? obs.strip() : "");
        if (observaciones.isBlank()) observaciones = null;

        DetalleVisitaItem item = new DetalleVisitaItem(
                material.getIdMaterial(),
                material.getNombreMaterial(),
                "Consumible",
                operacionMotivo,
                tipoDb,
                cantidad,
                false,
                null,
                null,
                null,
                null,
                observaciones
        );

        lineasVisita.add(item);
        actualizarContadorLineas();

        txtObsMaterial.clear();
        txtCantidadMaterial.setText("1");
    }

    @FXML
    private void onAgregarCarnet(ActionEvent event) {
        MaterialItem materialCarnet = cmbMaterialCarnet.getValue();
        if (materialCarnet == null) {
            Alertas.info("Material carné requerido", "Seleccione un material de tipo carné.");
            return;
        }

        String tipoEmision = cmbTipoEmisionCarnet.getValue();
        if (tipoEmision == null) {
            Alertas.info("Tipo de emisión requerido", "Seleccione el tipo de emisión del carné.");
            return;
        }

        String codigoCarnet = txtCodigoCarnet.getText();
        if (codigoCarnet == null || codigoCarnet.isBlank()) {
            Alertas.info("Código requerido", "Debe ingresar el código único impreso en la tarjeta del carné.");
            return;
        }

        ShiftAttendant impresor = cmbImpresor.getValue();
        if (impresor == null) {
            Alertas.info("Impresor requerido", "Debe seleccionar quién imprimió el carné.");
            return;
        }

        if (materialCarnet.getStock() <= 0) {
            Alertas.info("Sin existencias", "No hay tarjetas PVC disponibles en el inventario.");
            return;
        }

        String operacionMotivo;
        String numeroDenuncia;
        StringBuilder obsBuilder = new StringBuilder();

        switch (tipoEmision) {
            case OP_CARNET_NUEVO:
                operacionMotivo = "Nuevo (Primer carné)";
                obsBuilder.append("[Primer carné (Nuevo)]");
                break;
            case OP_CARNET_CAMBIO_RENGLON:
                operacionMotivo = "Cambio de renglón";
                obsBuilder.append("[Cambio de renglón]");
                break;
            case OP_CARNET_REPOSICION_EXTRAVIO:
                operacionMotivo = "Reposición por extravío";
                numeroDenuncia = txtNumeroDenuncia.getText();
                if (numeroDenuncia == null || numeroDenuncia.isBlank()) {
                    Alertas.info("Denuncia requerida",
                            "Para reposición por extravío es obligatorio el número de denuncia.");
                    return;
                }
                obsBuilder.append("[Reposición por extravío - Denuncia: ").append(numeroDenuncia.strip()).append("]");
                break;
            case OP_CARNET_REPOSICION_ROBO:
                operacionMotivo = "Reposición por robo";
                numeroDenuncia = txtNumeroDenuncia.getText();
                if (numeroDenuncia == null || numeroDenuncia.isBlank()) {
                    Alertas.info("Denuncia requerida",
                            "Para reposición por robo es obligatorio el número de denuncia.");
                    return;
                }
                obsBuilder.append("[Reposición por robo - Denuncia: ").append(numeroDenuncia.strip()).append("]");
                break;
            default:
                Alertas.error("Error interno", "Tipo de emisión no reconocido: " + tipoEmision);
                return;
        }

        String obsCarnet = txtObsCarnet.getText();
        if (obsCarnet != null && !obsCarnet.isBlank()) {
            obsBuilder.append(" ").append(obsCarnet.strip());
        }

        DetalleVisitaItem item = new DetalleVisitaItem(
                materialCarnet.getIdMaterial(),
                materialCarnet.getNombreMaterial(),
                "Carné",
                operacionMotivo,
                TipoMovimiento.ENTREGA,
                1,
                true,
                codigoCarnet.strip(),
                impresor.getPersonId(),
                impresor.getFullName(),
                null,
                obsBuilder.toString()
        );

        lineasVisita.add(item);
        actualizarContadorLineas();

        txtCodigoCarnet.clear();
        txtNumeroDenuncia.clear();
        txtObsCarnet.clear();
    }

    @FXML
    private void onQuitarLinea(ActionEvent event) {
        DetalleVisitaItem selected = tableLineas.getSelectionModel().getSelectedItem();
        if (selected != null) {
            lineasVisita.remove(selected);
            actualizarContadorLineas();
        } else {
            Alertas.info("Selección requerida", "Seleccione una línea de la tabla para quitarla.");
        }
    }

    @FXML
    private void onLimpiarLineas(ActionEvent event) {
        lineasVisita.clear();
        actualizarContadorLineas();
        renovarUuidVisita();
    }

    private void actualizarContadorLineas() {
        lblContadorLineas.setText("Líneas en la visita: "
                + DatosPrueba.numero(lineasVisita.size(), currentSession));
    }

    @FXML
    private void onConfirmarVisita(ActionEvent event) {
        if (lineasVisita.isEmpty()) {
            Alertas.info("Visita vacía", "Debe agregar al menos una línea de material o carné a la visita.");
            return;
        }

        boolean confirmar = Alertas.confirmar(
                "Confirmar Visita",
                esEnmascarado()
                        ? "¿Desea registrar y confirmar la visita?\n"
                                + "Esta acción descontará el stock correspondiente en el kardex."
                        : "¿Desea registrar y confirmar la entrega de " + lineasVisita.size() + " línea(s)?\n"
                                + "Esta acción descontará el stock correspondiente en el kardex."
        );

        if (!confirmar) return;

        String empId = txtEmpleadoId.getText();
        String renglon = txtRenglon.getText();
        String nom1 = txtNombre1.getText();
        String nom2 = txtNombre2.getText();
        String ape1 = txtApellido1.getText();
        String ape2 = txtApellido2.getText();
        String ubicacion = txtUbicacion.getText();
        String tel = txtTelefono.getText();
        List<DetalleVisitaItem> copiaLineas = new ArrayList<>(lineasVisita);

        String uuidActual = this.uuidVisitaActual;

        Tareas.ejecutarExclusivo(
                rootPane,
                "Registrar visita",
                () -> visitaService.registrarVisita(
                        currentSession,
                        uuidActual,
                        empId,
                        renglon,
                        nom1,
                        nom2,
                        ape1,
                        ape2,
                        ubicacion,
                        tel,
                        copiaLineas
                ),
                idVisita -> {
                    String mensaje = esEnmascarado()
                            ? "✔ La visita fue registrada exitosamente.\n"
                                    + "Los movimientos de kardex y emisión de carnet fueron procesados."
                            : "✔ La visita fue registrada exitosamente con el ID #" + idVisita + ".\n"
                                    + "Los movimientos de kardex y emisión de carnet fueron procesados.";
                    Alertas.info("Visita Registrada", mensaje);

                    renovarUuidVisita();

                    lineasVisita.clear();
                    actualizarContadorLineas();
                    txtEmpleadoId.clear();
                    txtRenglon.clear();
                    txtTelefono.clear();
                    txtNombre1.clear();
                    txtNombre2.clear();
                    txtApellido1.clear();
                    txtApellido2.clear();
                    txtUbicacion.clear();
                    lblSugerencia.setText("");

                    cargarMateriales();
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.info("Validación requerida", ve.getMessage());
                    } else {
                        Errores.mostrar("Error al registrar visita", "Registrar visita en MySQL", error);
                    }
                }
        );
    }

    private boolean esEnmascarado() {
        return currentSession != null && currentSession.isMasked();
    }

    private void renovarUuidVisita() {
        this.uuidVisitaActual = UUID.randomUUID().toString();
    }

    @FXML
    private void onVolver(ActionEvent event) {
        Stage stage = (Stage) txtEmpleadoId.getScene().getWindow();
        SceneManager.switchScene(stage, "principal.fxml", "Inventario RR.HH. — Congreso de la República");
    }
}
