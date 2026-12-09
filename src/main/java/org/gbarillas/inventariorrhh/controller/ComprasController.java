package org.gbarillas.inventariorrhh.controller;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.beans.property.ObjectProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.BitacoraItem;
import org.gbarillas.inventariorrhh.model.DetalleIngresoItem;
import org.gbarillas.inventariorrhh.model.DetalleSolicitudItem;
import org.gbarillas.inventariorrhh.model.DevolucionProveedorItem;
import org.gbarillas.inventariorrhh.model.DocumentoSolicitudItem;
import org.gbarillas.inventariorrhh.model.ExtravioItem;
import org.gbarillas.inventariorrhh.model.IngresoItem;
import org.gbarillas.inventariorrhh.model.LineaIngresoDraft;
import org.gbarillas.inventariorrhh.model.LineaSolicitudDraft;
import org.gbarillas.inventariorrhh.model.MaterialItem;
import org.gbarillas.inventariorrhh.model.ProveedorItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.SolicitudCompraItem;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.repository.ComprasRepository;
import org.gbarillas.inventariorrhh.repository.MaterialRepository;
import org.gbarillas.inventariorrhh.security.Sesion;
import org.gbarillas.inventariorrhh.service.ComprasService;
import org.gbarillas.inventariorrhh.service.ComprasService.ValidationException;
import org.gbarillas.inventariorrhh.util.Alertas;
import org.gbarillas.inventariorrhh.util.DatosPrueba;
import org.gbarillas.inventariorrhh.util.Errores;
import org.gbarillas.inventariorrhh.util.SceneManager;
import org.gbarillas.inventariorrhh.util.Tareas;

/**
 * Pantalla del modulo de compras, ingresos, devoluciones y bitacora.
 */
public class ComprasController {

    private static final DateTimeFormatter FORMATO_FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private record CargaInicial(
            List<ProveedorItem> proveedores,
            List<MaterialItem> materiales,
            List<SolicitudCompraItem> solicitudes,
            List<IngresoItem> ingresos,
            List<DevolucionProveedorItem> devoluciones,
            List<BitacoraItem> bitacora,
            List<ExtravioItem> extravios) {
    }

    @FXML private BorderPane root;
    @FXML private Label lblSesion;

    @FXML private Label lblKpiSolicitudes;
    @FXML private Label lblKpiPendientes;
    @FXML private Label lblKpiRecibidas;
    @FXML private Label lblKpiIngresos;
    @FXML private Label lblKpiDevoluciones;
    @FXML private Label lblKpiProveedores;

    @FXML private TabPane tabPane;
    @FXML private Tab tabSolicitudes;
    @FXML private Tab tabIngresos;
    @FXML private Tab tabDevoluciones;
    @FXML private Tab tabProveedores;
    @FXML private Tab tabBitacora;
    @FXML private Tab tabExtravios;

    @FXML private Button btnRefrescarSolicitudes;
    @FXML private Button btnRefrescarIngresos;
    @FXML private Button btnRefrescarDevoluciones;
    @FXML private Button btnVerDetalle;
    @FXML private Button btnAdjuntarDocumento;
    @FXML private Button btnAgregarLineaSolicitud;
    @FXML private Button btnCrearSolicitud;

    @FXML private ComboBox<String> cbTipoDocumento;
    @FXML private ComboBox<ProveedorItem> cbProveedor;
    @FXML private ComboBox<MaterialItem> cbMaterialSolicitud;
    @FXML private TextField txtSolicitadoA;
    @FXML private TextField txtObservacionesSolicitud;
    @FXML private CheckBox chkSolicitado;
    @FXML private ComboBox<MaterialItem> cbMaterialIngreso;
    @FXML private TextField txtCantidadSolicitud;
    @FXML private TextField txtMarcaSolicitud;

    @FXML private TableView<SolicitudCompraItem> tblSolicitudes;
    @FXML private TableColumn<SolicitudCompraItem, Boolean> colEnviadaSolicitud;
    @FXML private TableColumn<SolicitudCompraItem, String> colEstadoSolicitud;
    @FXML private TableView<DetalleSolicitudItem> tblDetalleSolicitud;
    @FXML private TableView<DocumentoSolicitudItem> tblDocumentos;
    @FXML private VBox documentosBox;
    @FXML private TitledPane titledNuevaSolicitud;
    @FXML private Label lblErrorSolicitud;

    @FXML private TableView<LineaSolicitudDraft> tblLineasSolicitud;

    @FXML private TableView<SolicitudCompraItem> tblSolicitudesIngreso;
    @FXML private TableColumn<SolicitudCompraItem, String> colEstadoSolicitudIngreso;
    @FXML private Button btnCargarSolicitudIngreso;
    @FXML private TableView<DetalleSolicitudItem> tblLineasIngreso;
    @FXML private TitledPane titledIngreso;
    @FXML private CheckBox chkMaterialAdicional;
    @FXML private ComboBox<String> cbEstadoIngreso;
    @FXML private TextField txtCantidadIngreso;
    @FXML private TextField txtObservacionesIngreso;
    @FXML private Button btnAgregarLineaIngreso;
    @FXML private TableView<LineaIngresoDraft> tblLineasIngresoDraft;
    @FXML private TableColumn<LineaIngresoDraft, String> colEstadoLineaIngreso;
    @FXML private Button btnRegistrarIngreso;
    @FXML private Label lblErrorIngreso;
    @FXML private TableView<IngresoItem> tblIngresos;

    @FXML private TableView<IngresoItem> tblIngresosDevolucion;
    @FXML private Button btnCargarIngresoDevolucion;
    @FXML private TableView<DetalleIngresoItem> tblDetalleDevolucion;
    @FXML private TableColumn<DetalleIngresoItem, String> colEstadoDetalleDevolucion;
    @FXML private TitledPane titledDevolucion;
    @FXML private TextField txtCantidadDevolucion;
    @FXML private TextField txtMotivoDevolucion;
    @FXML private Button btnRegistrarDevolucion;
    @FXML private Label lblErrorDevolucion;
    @FXML private TableView<DevolucionProveedorItem> tblDevoluciones;

    @FXML private TableView<ProveedorItem> tblProveedores;
    @FXML private TableColumn<ProveedorItem, Boolean> colActivoProveedor;
    @FXML private Button btnRefrescarProveedores;
    @FXML private Button btnCrearProveedor;
    @FXML private TitledPane titledNuevoProveedor;
    @FXML private Label lblErrorProveedor;
    @FXML private TextField txtProveedorNombre;
    @FXML private TextField txtProveedorContacto;
    @FXML private TextField txtProveedorTelefono;
    @FXML private TextField txtProveedorCorreo;
    @FXML private TextField txtProveedorDireccion;

    @FXML private ComboBox<String> cbModuloBitacora;
    @FXML private DatePicker dpDesdeBitacora;
    @FXML private DatePicker dpHastaBitacora;
    @FXML private Button btnRefrescarBitacora;
    @FXML private TableView<BitacoraItem> tblBitacora;

    @FXML private DatePicker dpDesdeExtravio;
    @FXML private DatePicker dpHastaExtravio;
    @FXML private Button btnRefrescarExtravios;
    @FXML private TableView<ExtravioItem> tblExtravios;

    private Db db;
    private ComprasRepository repository;
    private ComprasService service;
    private MaterialRepository materialRepository;

    private UserSession session;
    private boolean canManage;

    private final ObservableList<ProveedorItem> proveedores = FXCollections.observableArrayList();
    private final ObservableList<MaterialItem> materiales = FXCollections.observableArrayList();
    private final ObservableList<SolicitudCompraItem> solicitudes = FXCollections.observableArrayList();
    private final ObservableList<DetalleSolicitudItem> detalleSolicitud = FXCollections.observableArrayList();
    private final ObservableList<DocumentoSolicitudItem> documentos = FXCollections.observableArrayList();
    private final ObservableList<DetalleSolicitudItem> lineasSolicitud = FXCollections.observableArrayList();
    private final ObservableList<LineaSolicitudDraft> lineasSolicitudDraft = FXCollections.observableArrayList();
    private final ObservableList<DetalleSolicitudItem> lineasIngreso = FXCollections.observableArrayList();
    private final ObservableList<LineaIngresoDraft> lineasIngresoDraft = FXCollections.observableArrayList();
    private final ObservableList<IngresoItem> ingresos = FXCollections.observableArrayList();
    private final ObservableList<DetalleIngresoItem> detalleIngreso = FXCollections.observableArrayList();
    private final ObservableList<DevolucionProveedorItem> devoluciones = FXCollections.observableArrayList();
    private final ObservableList<BitacoraItem> bitacora = FXCollections.observableArrayList();
    private final ObservableList<ExtravioItem> extravios = FXCollections.observableArrayList();

    private DetalleSolicitudItem lineaSolicitudSeleccionada;

    public void initialize() {
        ComprasRepository repo;
        MaterialRepository materialRepo;
        ComprasService comprasService;
        try {
            db = new Db(AppConfig.load());
            repo = new ComprasRepository(db);
            comprasService = new ComprasService(repo);
            materialRepo = new MaterialRepository(db);
            repository = repo;
            service = comprasService;
            materialRepository = materialRepo;
        } catch (RuntimeException ex) {
            Errores.mostrar("Error de configuracion", "Inicializar Compras", ex);
            return;
        }

        session = Sesion.get().getUserSession();
        if (session == null) {
            Alertas.error("Sesion requerida", "No hay una sesion activa. Vuelva a iniciar sesion.");
            return;
        }

        lblSesion.setText(session.getUsername() + " - " + session.getRole().getDatabaseValue()
                + DatosPrueba.sufijoModoPrueba(session));
        canManage = session.getRole() == Role.MANAGER
                || session.getRole() == Role.DEVELOPER;

        cbTipoDocumento.getItems().addAll("OFICIO", "REQUISICION");
        cbTipoDocumento.getSelectionModel().selectFirst();
        cbEstadoIngreso.getItems().addAll("BUEN_ESTADO", "MAL_ESTADO", "NO_ES_LO_SOLICITADO");
        cbEstadoIngreso.getSelectionModel().selectFirst();
        cbMaterialIngreso.setDisable(true);
        cbModuloBitacora.getItems().addAll("TODOS", "COMPRAS", "INVENTARIO");
        cbModuloBitacora.getSelectionModel().selectFirst();

        configurarColumnasEstado();
        configurarColumnasFecha();

        titledNuevoProveedor.setVisible(canManage);
        titledNuevoProveedor.setManaged(canManage);
        documentosBox.setVisible(canManage);
        documentosBox.setManaged(canManage);
        titledNuevaSolicitud.setVisible(canManage);
        titledNuevaSolicitud.setManaged(canManage);
        if (session.getRole() == Role.OPERATOR) {
            tabPane.getTabs().remove(tabBitacora);
        } else {
            if (!tabPane.getTabs().contains(tabBitacora)) {
                tabPane.getTabs().add(tabBitacora);
            }
        }

        ChangeListener<DetalleSolicitudItem> listenerLineaSolicitud = (observableValue, oldValue, newValue) -> {
            if (newValue != null) {
                lineaSolicitudSeleccionada = newValue;
            }
        };
        tblLineasIngreso.getSelectionModel().selectedItemProperty().addListener(listenerLineaSolicitud);

        Tareas.ejecutarCompartido(
                root,
                "Cargando modulo de compras",
                () -> {
                    if (esEnmascarado()) {
                        return new CargaInicial(List.of(), List.of(), List.of(), List.of(),
                                List.of(), List.of(), List.of());
                    }
                    List<ProveedorItem> provs = service.listarProveedores(session);
                    List<MaterialItem> mats = materialRepository.listarMaterialesActivos();
                    List<SolicitudCompraItem> sols = service.listarSolicitudes(session);
                    List<IngresoItem> ings = service.listarIngresos(session);
                    List<DevolucionProveedorItem> devs = service.listarDevoluciones(session);
                    List<BitacoraItem> bits = canManage
                            ? service.listarBitacora(session, null, null, null)
                            : List.of();
                    List<ExtravioItem> exs = service.listarExtravios(session, null, null);
                    return new CargaInicial(provs, mats, sols, ings, devs, bits, exs);
                },
                this::aplicarCarga,
                error -> Errores.mostrar("Error", "Cargando compras", error));
    }

    private void aplicarCarga(CargaInicial carga) {
        proveedores.setAll(carga.proveedores());
        materiales.setAll(carga.materiales());
        solicitudes.setAll(carga.solicitudes());
        ingresos.setAll(carga.ingresos());
        devoluciones.setAll(carga.devoluciones());
        bitacora.setAll(carga.bitacora());
        extravios.setAll(carga.extravios());
        detalleSolicitud.clear();
        documentos.clear();
        lineasSolicitud.clear();
        lineasSolicitudDraft.clear();
        lineasIngreso.clear();
        lineasIngresoDraft.clear();
        detalleIngreso.clear();

        tblProveedores.setItems(proveedores);
        tblSolicitudes.setItems(solicitudes);
        tblSolicitudesIngreso.setItems(solicitudes);
        tblIngresos.setItems(ingresos);
        tblIngresosDevolucion.setItems(ingresos);
        tblDevoluciones.setItems(devoluciones);
        tblBitacora.setItems(bitacora);
        tblExtravios.setItems(extravios);
        tblDocumentos.setItems(documentos);
        tblLineasSolicitud.setItems(lineasSolicitudDraft);

        cbProveedor.setItems(proveedores);
        cbMaterialSolicitud.setItems(materiales);
        cbMaterialIngreso.setItems(materiales);

        lblSesion.setText(session.getUsername() + " - " + session.getRole().getDatabaseValue()
                + DatosPrueba.sufijoModoPrueba(session));
        if (session.getRole() == Role.OPERATOR) {
            tabPane.getTabs().remove(tabBitacora);
        } else {
            if (!tabPane.getTabs().contains(tabBitacora)) {
                tabPane.getTabs().add(tabBitacora);
            }
        }
        actualizarKpis();
        if (esEnmascarado()) {
            tblSolicitudes.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            tblSolicitudesIngreso.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            tblIngresos.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            tblIngresosDevolucion.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            tblDevoluciones.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            tblProveedores.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            tblBitacora.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            tblExtravios.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            tblDetalleSolicitud.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            tblDocumentos.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            tblLineasIngreso.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            tblDetalleDevolucion.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
        }
    }

    private boolean esEnmascarado() {
        return session != null && session.isMasked();
    }

    private void configurarColumnasEstado() {
        if (colEnviadaSolicitud != null) {
            colEnviadaSolicitud.setCellFactory(columna -> celdaEnviada());
        }
        if (colEstadoSolicitud != null) {
            colEstadoSolicitud.setCellFactory(columna -> celdaBadge(
                    ComprasController::etiquetaEstadoSolicitud,
                    ComprasController::claseEstadoSolicitud));
        }
        if (colEstadoSolicitudIngreso != null) {
            colEstadoSolicitudIngreso.setCellFactory(columna -> celdaBadge(
                    ComprasController::etiquetaEstadoSolicitud,
                    ComprasController::claseEstadoSolicitud));
        }
        if (colEstadoLineaIngreso != null) {
            colEstadoLineaIngreso.setCellFactory(columna -> celdaBadge(
                    ComprasController::etiquetaEstadoMaterial,
                    ComprasController::claseEstadoMaterial));
        }
        if (colEstadoDetalleDevolucion != null) {
            colEstadoDetalleDevolucion.setCellFactory(columna -> celdaBadge(
                    ComprasController::etiquetaEstadoMaterial,
                    ComprasController::claseEstadoMaterial));
        }
        if (colActivoProveedor != null) {
            colActivoProveedor.setCellFactory(columna -> celdaActivo());
        }
    }

    private void configurarColumnasFecha() {
        configurarFecha(tblSolicitudes, 1);
        configurarFecha(tblIngresos, 2);
        configurarFecha(tblIngresosDevolucion, 4);
        configurarFecha(tblDevoluciones, 1);
        configurarFecha(tblBitacora, 1);
        configurarFecha(tblExtravios, 1);
    }

    @SuppressWarnings("unchecked")
    private static void configurarFecha(TableView<?> tabla, int indice) {
        if (tabla == null || indice < 0 || indice >= tabla.getColumns().size()) {
            return;
        }
        TableColumn<Object, Object> columna = (TableColumn<Object, Object>) tabla.getColumns().get(indice);
        columna.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Object valor, boolean empty) {
                super.updateItem(valor, empty);
                if (empty || valor == null) {
                    setText(null);
                    return;
                }
                if (valor instanceof LocalDateTime fecha) {
                    setText(fecha.format(FORMATO_FECHA_HORA));
                } else if (valor instanceof LocalDate fecha) {
                    setText(fecha.format(FORMATO_FECHA));
                } else {
                    setText(String.valueOf(valor));
                }
            }
        });
    }

    private static <T> TableCell<T, String> celdaBadge(
            Function<String, String> etiqueta, Function<String, String> clase) {
        return new TableCell<>() {
            @Override
            protected void updateItem(String valor, boolean empty) {
                super.updateItem(valor, empty);
                if (empty || valor == null || valor.isBlank()) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label badge = new Label(etiqueta.apply(valor));
                badge.getStyleClass().add("badge");
                badge.getStyleClass().add(clase.apply(valor));
                setGraphic(badge);
                setText(null);
            }
        };
    }

    private static TableCell<SolicitudCompraItem, Boolean> celdaEnviada() {
        return new TableCell<>() {
            @Override
            protected void updateItem(Boolean enviada, boolean empty) {
                super.updateItem(enviada, empty);
                if (empty || enviada == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label badge = new Label(enviada ? "Enviada" : "Pendiente");
                badge.getStyleClass().addAll("badge", enviada ? "badge-success" : "badge-warning");
                setGraphic(badge);
                setText(null);
            }
        };
    }

    private static TableCell<ProveedorItem, Boolean> celdaActivo() {
        return new TableCell<>() {
            @Override
            protected void updateItem(Boolean activo, boolean empty) {
                super.updateItem(activo, empty);
                if (empty || activo == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label badge = new Label(activo ? "Activo" : "Inactivo");
                badge.getStyleClass().addAll("badge", activo ? "badge-success" : "badge-danger");
                setGraphic(badge);
                setText(null);
            }
        };
    }

    private static String etiquetaEstadoSolicitud(String estado) {
        if (estado == null) {
            return "";
        }
        return switch (estado) {
            case "SOLICITADA" -> "Solicitada";
            case "RECIBIDA_PARCIAL" -> "Recibida parcial";
            case "RECIBIDA" -> "Recibida";
            case "CANCELADA" -> "Cancelada";
            default -> estado;
        };
    }

    private static String claseEstadoSolicitud(String estado) {
        if (estado == null) {
            return "badge-info";
        }
        return switch (estado) {
            case "SOLICITADA" -> "badge-warning";
            case "RECIBIDA_PARCIAL" -> "badge-info";
            case "RECIBIDA" -> "badge-success";
            case "CANCELADA" -> "badge-danger";
            default -> "badge-info";
        };
    }

    private static String etiquetaEstadoMaterial(String estado) {
        if (estado == null) {
            return "";
        }
        return switch (estado) {
            case "BUEN_ESTADO" -> "Buen estado";
            case "MAL_ESTADO" -> "Mal estado";
            case "NO_ES_LO_SOLICITADO" -> "No es lo solicitado";
            default -> estado;
        };
    }

    private static String claseEstadoMaterial(String estado) {
        if (estado == null) {
            return "badge-info";
        }
        return switch (estado) {
            case "BUEN_ESTADO" -> "badge-success";
            case "MAL_ESTADO" -> "badge-danger";
            case "NO_ES_LO_SOLICITADO" -> "badge-warning";
            default -> "badge-info";
        };
    }

    private void actualizarKpis() {
        if (lblKpiSolicitudes == null) {
            return;
        }
        if (esEnmascarado()) {
            lblKpiSolicitudes.setText(DatosPrueba.MASCARA);
            lblKpiPendientes.setText(DatosPrueba.MASCARA);
            lblKpiRecibidas.setText(DatosPrueba.MASCARA);
            lblKpiIngresos.setText(DatosPrueba.MASCARA);
            lblKpiDevoluciones.setText(DatosPrueba.MASCARA);
            lblKpiProveedores.setText(DatosPrueba.MASCARA);
            return;
        }
        long pendientes = solicitudes.stream()
                .filter(s -> "SOLICITADA".equals(s.getEstado()) || "RECIBIDA_PARCIAL".equals(s.getEstado()))
                .count();
        long recibidas = solicitudes.stream()
                .filter(s -> "RECIBIDA".equals(s.getEstado()))
                .count();
        long activos = proveedores.stream().filter(ProveedorItem::isActivo).count();
        lblKpiSolicitudes.setText(String.valueOf(solicitudes.size()));
        lblKpiPendientes.setText(String.valueOf(pendientes));
        lblKpiRecibidas.setText(String.valueOf(recibidas));
        lblKpiIngresos.setText(String.valueOf(ingresos.size()));
        lblKpiDevoluciones.setText(String.valueOf(devoluciones.size()));
        lblKpiProveedores.setText(String.valueOf(activos));
    }

    private void mostrarError(Label etiqueta, String mensaje) {
        if (etiqueta == null) {
            return;
        }
        etiqueta.setText(mensaje);
        etiqueta.setVisible(true);
        etiqueta.setManaged(true);
    }

    private void limpiarError(Label etiqueta) {
        if (etiqueta == null) {
            return;
        }
        etiqueta.setText("");
        etiqueta.setVisible(false);
        etiqueta.setManaged(false);
    }

    @FXML
    private void onVolver(ActionEvent event) {
        Stage stage = (Stage) root.getScene().getWindow();
        SceneManager.switchScene(stage, "principal.fxml", "Panel - Inventario RR.HH.");
    }

    @FXML
    private void onRefrescarSolicitudes(ActionEvent event) {
        cargarSolicitudes();
    }

    private void cargarSolicitudes() {
        if (esEnmascarado()) {
            solicitudes.clear();
            actualizarKpis();
            return;
        }
        Tareas.ejecutarExclusivo(
                tblSolicitudes,
                "Cargando solicitudes",
                () -> {
                    List<SolicitudCompraItem> lista = service.listarSolicitudes(session);
                    return lista;
                },
                lista -> {
                    solicitudes.clear();
                    solicitudes.addAll(lista);
                    tblSolicitudes.setItems(solicitudes);
                    tblSolicitudesIngreso.setItems(solicitudes);
                    actualizarKpis();
                },
                error -> Errores.mostrar("Error", "Cargar solicitudes", error));
    }

    @FXML
    private void onRefrescarIngresos(ActionEvent event) {
        cargarIngresos();
    }

    private void cargarIngresos() {
        if (esEnmascarado()) {
            ingresos.clear();
            actualizarKpis();
            return;
        }
        Tareas.ejecutarExclusivo(
                tblIngresos,
                "Cargando ingresos",
                () -> {
                    List<IngresoItem> lista = service.listarIngresos(session);
                    return lista;
                },
                lista -> {
                    ingresos.clear();
                    ingresos.addAll(lista);
                    tblIngresos.setItems(ingresos);
                    tblIngresosDevolucion.setItems(ingresos);
                    actualizarKpis();
                },
                error -> Errores.mostrar("Error", "Cargar ingresos", error));
    }

    @FXML
    private void onRefrescarProveedores(ActionEvent event) {
        cargarProveedores();
    }

    private void cargarProveedores() {
        if (esEnmascarado()) {
            proveedores.clear();
            actualizarKpis();
            return;
        }
        Tareas.ejecutarExclusivo(
                tblProveedores,
                "Cargando proveedores",
                () -> service.listarProveedores(session),
                lista -> {
                    proveedores.clear();
                    proveedores.addAll(lista);
                    tblProveedores.setItems(proveedores);
                    cbProveedor.setItems(proveedores);
                    actualizarKpis();
                },
                error -> Errores.mostrar("Error", "Cargar proveedores", error));
    }

    @FXML
    private void onRefrescarBitacora(ActionEvent event) {
        if (esEnmascarado()) {
            bitacora.clear();
            return;
        }
        LocalDate desde = dpDesdeBitacora.getValue();
        LocalDate hasta = dpHastaBitacora.getValue();
        String modulo = cbModuloBitacora.getValue();
        Tareas.ejecutarExclusivo(
                tblBitacora,
                "Cargando bitacora",
                () -> service.listarBitacora(session, modulo, desde, hasta),
                lista -> bitacora.setAll(lista),
                error -> Errores.mostrar("Error", "Cargar bitacora", error));
    }

    @FXML
    private void onRefrescarExtravios(ActionEvent event) {
        if (esEnmascarado()) {
            extravios.clear();
            return;
        }
        LocalDate desde = dpDesdeExtravio.getValue();
        LocalDate hasta = dpHastaExtravio.getValue();
        Tareas.ejecutarExclusivo(
                tblExtravios,
                "Cargando extravios",
                () -> service.listarExtravios(session, desde, hasta),
                lista -> extravios.setAll(lista),
                error -> Errores.mostrar("Error", "Cargar extravios", error));
    }

    @FXML
    private void onCrearProveedor(ActionEvent event) {
        limpiarError(lblErrorProveedor);
        if (txtProveedorNombre.getText() == null || txtProveedorNombre.getText().isBlank()) {
            mostrarError(lblErrorProveedor, "El nombre del proveedor es obligatorio.");
            return;
        }
        try {
            int id = service.crearProveedor(
                    session,
                    txtProveedorNombre.getText(),
                    txtProveedorContacto.getText(),
                    txtProveedorTelefono.getText(),
                    txtProveedorCorreo.getText(),
                    txtProveedorDireccion.getText());
            Alertas.info("Proveedor creado", esEnmascarado()
                    ? "El proveedor fue registrado exitosamente."
                    : "El proveedor fue registrado con el identificador #" + id + ".");
            limpiarProveedor();
            cargarProveedores();
        } catch (ValidationException ex) {
            mostrarError(lblErrorProveedor, ex.getMessage());
        } catch (Exception ex) {
            Errores.mostrar("Error", "Crear proveedor", ex);
        }
    }

    private void limpiarProveedor() {
        txtProveedorNombre.clear();
        txtProveedorContacto.clear();
        txtProveedorTelefono.clear();
        txtProveedorCorreo.clear();
        txtProveedorDireccion.clear();
        limpiarError(lblErrorProveedor);
    }

    @FXML
    private void onLimpiarProveedor(ActionEvent event) {
        limpiarProveedor();
    }

    @FXML
    private void onAgregarLineaSolicitud(ActionEvent event) {
        limpiarError(lblErrorSolicitud);
        MaterialItem material = cbMaterialSolicitud.getValue();
        if (material == null) {
            mostrarError(lblErrorSolicitud, "Seleccione un material para la solicitud.");
            return;
        }
        int cantidad;
        try {
            cantidad = Integer.parseInt(txtCantidadSolicitud.getText().strip());
        } catch (NumberFormatException e) {
            mostrarError(lblErrorSolicitud, "Ingrese una cantidad entera mayor que cero.");
            return;
        }
        if (cantidad <= 0) {
            mostrarError(lblErrorSolicitud, "Ingrese una cantidad entera mayor que cero.");
            return;
        }
        LineaSolicitudDraft linea = new LineaSolicitudDraft(
                material.getIdMaterial(), material.getNombreMaterial(), cantidad, txtMarcaSolicitud.getText().strip());
        boolean reemplazar = lineasSolicitudDraft.stream()
                .anyMatch(l -> l.getIdMaterial().equals(linea.getIdMaterial()));
        if (reemplazar) {
            int index = indexOf(linea.getIdMaterial());
            if (index >= 0) {
                lineasSolicitudDraft.set(index, linea);
            }
        } else {
            lineasSolicitudDraft.add(linea);
        }
        tblLineasSolicitud.setItems(lineasSolicitudDraft);
        txtCantidadSolicitud.clear();
        txtMarcaSolicitud.clear();
    }

    private int indexOf(String idMaterial) {
        for (int i = 0; i < lineasSolicitudDraft.size(); i++) {
            if (lineasSolicitudDraft.get(i).getIdMaterial().equals(idMaterial)) {
                return i;
            }
        }
        return -1;
    }

    @FXML
    private void onCrearSolicitud(ActionEvent event) {
        limpiarError(lblErrorSolicitud);
        try {
            int id = service.crearSolicitud(
                    session,
                    cbProveedor.getValue() == null ? null : cbProveedor.getValue().getIdProveedor(),
                    txtSolicitadoA.getText(),
                    txtObservacionesSolicitud.getText(),
                    chkSolicitado.isSelected(),
                    lineasSolicitudDraft);
            Alertas.info("Solicitud creada", esEnmascarado()
                    ? "La solicitud fue registrada exitosamente."
                    : "La solicitud fue registrada con el identificador #" + id + ".");
            limpiarSolicitud();
            cargarSolicitudes();
        } catch (ValidationException ex) {
            mostrarError(lblErrorSolicitud, ex.getMessage());
        } catch (Exception ex) {
            Errores.mostrar("Error", "Crear solicitud", ex);
        }
    }

    private void limpiarSolicitud() {
        lineasSolicitudDraft.clear();
        tblLineasSolicitud.setItems(lineasSolicitudDraft);
        txtSolicitadoA.clear();
        txtObservacionesSolicitud.clear();
        chkSolicitado.setSelected(false);
        cbProveedor.setValue(null);
        cbMaterialSolicitud.setValue(null);
        txtCantidadSolicitud.clear();
        txtMarcaSolicitud.clear();
        limpiarError(lblErrorSolicitud);
    }

    @FXML
    private void onLimpiarSolicitud(ActionEvent event) {
        limpiarSolicitud();
    }

    @FXML
    private void onVerDetalleSolicitud(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        SolicitudCompraItem seleccionada = tblSolicitudes.getSelectionModel().getSelectedItem();
        if (seleccionada == null) {
            Alertas.info("Solicitud requerida", "Seleccione una solicitud para ver su detalle.");
            return;
        }
        try {
            detalleSolicitud.setAll(service.listarDetalleSolicitud(session, seleccionada.getIdSolicitud()));
            tblDetalleSolicitud.setItems(detalleSolicitud);
            documentos.setAll(service.listarDocumentos(session, seleccionada.getIdSolicitud()));
            tblDocumentos.setItems(documentos);
        } catch (Exception ex) {
            Errores.mostrar("Error", "Ver detalle de solicitud", ex);
        }
    }

    @FXML
    private void onAdjuntarDocumento(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        SolicitudCompraItem seleccionada = tblSolicitudes.getSelectionModel().getSelectedItem();
        if (seleccionada == null) {
            Alertas.info("Solicitud requerida", "Seleccione una solicitud para adjuntar su documento.");
            return;
        }
        String tipo = cbTipoDocumento.getValue();
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Seleccionar Oficio o Requisicion (JPG/PNG)");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "Imágenes de documento (*.jpg, *.jpeg, *.png)", "*.jpg", "*.jpeg", "*.png"));
        Stage stage = (Stage) tblSolicitudes.getScene().getWindow();
        File archivo = fileChooser.showOpenDialog(stage);
        if (archivo == null) {
            return;
        }
        try {
            int id = service.adjuntarDocumento(session, seleccionada.getIdSolicitud(), tipo, archivo);
            Alertas.info("Documento guardado", "El documento de la solicitud #" + seleccionada.getIdSolicitud() + " fue registrado como #" + id + ".");
            refreshDocumentos(seleccionada.getIdSolicitud());
            cargarSolicitudes();
        } catch (Exception ex) {
            Errores.mostrar("Error", "Adjuntar documento", ex);
        }
    }

    @FXML
    private void onCargarSolicitudIngreso(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        SolicitudCompraItem seleccionada = tblSolicitudesIngreso.getSelectionModel().getSelectedItem();
        if (seleccionada == null) {
            Alertas.info("Solicitud requerida", "Seleccione una solicitud para cargar sus lineas.");
            return;
        }
        try {
            lineasIngreso.setAll(service.listarDetalleSolicitud(session, seleccionada.getIdSolicitud()));
            tblLineasIngreso.setItems(lineasIngreso);
            lineasIngresoDraft.clear();
            tblLineasIngresoDraft.setItems(lineasIngresoDraft);
            if (!lineasIngreso.isEmpty()) {
                lineaSolicitudSeleccionada = lineasIngreso.get(0);
            }
        } catch (Exception ex) {
            Errores.mostrar("Error", "Cargar lineas de solicitud", ex);
        }
    }

    @FXML
    private void onCambiarMaterialAdicional(ActionEvent event) {
        boolean adicional = chkMaterialAdicional.isSelected();
        cbMaterialIngreso.setDisable(!adicional);
        if (!adicional && lineaSolicitudSeleccionada != null) {
            MaterialItem material = materiales.stream()
                    .filter(m -> m.getIdMaterial().equals(lineaSolicitudSeleccionada.getIdMaterial()))
                    .findFirst()
                    .orElse(null);
            if (material != null) {
                cbMaterialIngreso.setValue(material);
            }
        }
    }

    @FXML
    private void onAgregarLineaIngreso(ActionEvent event) {
        limpiarError(lblErrorIngreso);
        Integer cantidad = parseCantidad(txtCantidadIngreso.getText());
        if (cantidad == null) {
            mostrarError(lblErrorIngreso, "Ingrese una cantidad entera válida.");
            return;
        }
        if (cantidad <= 0) {
            mostrarError(lblErrorIngreso, "Ingrese una cantidad mayor que cero.");
            return;
        }
        ObservableList<LineaIngresoDraft> lineas = lineasIngresoDraft;
        LineaIngresoDraft nueva;
        if (chkMaterialAdicional.isSelected()) {
            MaterialItem material = cbMaterialIngreso.getValue();
            if (material == null) {
                mostrarError(lblErrorIngreso, "Seleccione un material adicional.");
                return;
            }
            nueva = new LineaIngresoDraft(
                    null, material.getIdMaterial(), material.getNombreMaterial(),
                    cantidad, cbEstadoIngreso.getValue(), true, txtObservacionesIngreso.getText());
        } else {
            if (lineaSolicitudSeleccionada == null) {
                mostrarError(lblErrorIngreso, "Seleccione una línea de la solicitud.");
                return;
            }
            int idDetalle = lineaSolicitudSeleccionada.getIdDetalle();
            MaterialItem material = materiales.stream()
                    .filter(m -> m.getIdMaterial().equals(lineaSolicitudSeleccionada.getIdMaterial()))
                    .findFirst()
                    .orElse(null);
            if (material == null) {
                mostrarError(lblErrorIngreso, "No se encontró el material en el catálogo.");
                return;
            }
            nueva = new LineaIngresoDraft(
                    idDetalle, material.getIdMaterial(), material.getNombreMaterial(),
                    cantidad, cbEstadoIngreso.getValue(), false, txtObservacionesIngreso.getText());
        }
        if (lineas.stream().anyMatch(l -> java.util.Objects.equals(l.getIdMaterial(), nueva.getIdMaterial())
                && java.util.Objects.equals(l.getEstadoMaterial(), nueva.getEstadoMaterial()))) {
            mostrarError(lblErrorIngreso, "La línea ya fue agregada al ingreso.");
            return;
        }
        lineas.add(nueva);
        tblLineasIngresoDraft.setItems(lineas);
        txtCantidadIngreso.clear();
        txtObservacionesIngreso.clear();
        cbEstadoIngreso.getSelectionModel().selectFirst();
        if (chkMaterialAdicional.isSelected()) {
            chkMaterialAdicional.setSelected(false);
            cbMaterialIngreso.setDisable(true);
        } else {
            txtCantidadIngreso.clear();
            txtObservacionesIngreso.clear();
        }
    }

    /** Devuelve null si el texto no es un entero valido; el controller muestra el error. */
    private Integer parseCantidad(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(valor.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @FXML
    private void onRegistrarIngreso(ActionEvent event) {
        limpiarError(lblErrorIngreso);
        if (tblSolicitudesIngreso.getSelectionModel().getSelectedItem() == null) {
            mostrarError(lblErrorIngreso, "Seleccione una solicitud para registrar el ingreso.");
            return;
        }
        try {
            int idSolicitud = tblSolicitudesIngreso.getSelectionModel().getSelectedItem().getIdSolicitud();
            int id = service.registrarIngreso(session, idSolicitud, txtObservacionesIngreso.getText(), lineasIngresoDraft);
            Alertas.info("Ingreso registrado", esEnmascarado()
                    ? "El ingreso fue registrado exitosamente."
                    : "El ingreso fue registrado con el identificador #" + id + ".");
            limpiarIngreso();
            cargarIngresos();
            cargarSolicitudes();
        } catch (ValidationException ex) {
            mostrarError(lblErrorIngreso, ex.getMessage());
        } catch (Exception ex) {
            Errores.mostrar("Error", "Registrar ingreso", ex);
        }
    }

    private void limpiarIngreso() {
        lineasIngresoDraft.clear();
        tblLineasIngresoDraft.setItems(lineasIngresoDraft);
        txtCantidadIngreso.clear();
        txtObservacionesIngreso.clear();
        chkMaterialAdicional.setSelected(false);
        cbMaterialIngreso.setDisable(true);
        cbEstadoIngreso.getSelectionModel().selectFirst();
        limpiarError(lblErrorIngreso);
    }

    @FXML
    private void onLimpiarIngreso(ActionEvent event) {
        limpiarIngreso();
    }

    @FXML
    private void onCargarIngresoDevolucion(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        IngresoItem seleccionado = tblIngresosDevolucion.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            Alertas.info("Ingreso requerido", "Seleccione un ingreso para ver sus lineas.");
            return;
        }
        try {
            detalleIngreso.setAll(service.listarDetalleIngreso(session, seleccionado.getIdIngreso()));
            tblDetalleDevolucion.setItems(detalleIngreso);
        } catch (Exception ex) {
            Errores.mostrar("Error", "Cargar lineas del ingreso", ex);
        }
    }

    @FXML
    private void onRegistrarDevolucion(ActionEvent event) {
        limpiarError(lblErrorDevolucion);
        DetalleIngresoItem seleccionado = tblDetalleDevolucion.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            mostrarError(lblErrorDevolucion, "Seleccione una línea de ingreso para devolver.");
            return;
        }
        Integer cantidad = parseCantidad(txtCantidadDevolucion.getText());
        if (cantidad == null) {
            mostrarError(lblErrorDevolucion, "Ingrese una cantidad entera válida.");
            return;
        }
        if (cantidad <= 0) {
            mostrarError(lblErrorDevolucion, "Ingrese una cantidad mayor que cero.");
            return;
        }
        try {
            int id = service.registrarDevolucion(
                    session, seleccionado.getIdDetalleIngreso(),
                    cantidad, txtMotivoDevolucion.getText());
            Alertas.info("Devolución registrada", esEnmascarado()
                    ? "La devolución fue registrada exitosamente."
                    : "La devolución fue registrada con el identificador #" + id + ".");
            txtCantidadDevolucion.clear();
            txtMotivoDevolucion.clear();
            refreshDevoluciones();
            cargarIngresos();
        } catch (ValidationException ex) {
            mostrarError(lblErrorDevolucion, ex.getMessage());
        } catch (Exception ex) {
            Errores.mostrar("Error", "Registrar devolución", ex);
        }
    }

    @FXML
    private void onLimpiarDevolucion(ActionEvent event) {
        txtCantidadDevolucion.clear();
        txtMotivoDevolucion.clear();
        limpiarError(lblErrorDevolucion);
    }

    @FXML
    private void onRefrescarDevoluciones(ActionEvent event) {
        refreshDevoluciones();
    }

    private void refreshDevoluciones() {
        if (esEnmascarado()) {
            devoluciones.clear();
            actualizarKpis();
            return;
        }
        Tareas.ejecutarExclusivo(
                tblDevoluciones,
                "Cargando devoluciones",
                () -> service.listarDevoluciones(session),
                lista -> {
                    devoluciones.setAll(lista);
                    actualizarKpis();
                },
                error -> Errores.mostrar("Error", "Cargar devoluciones", error));
    }

    private void refreshDocumentos(int idSolicitud) {
        if (esEnmascarado()) {
            documentos.clear();
            return;
        }
        Tareas.ejecutarExclusivo(
                tblDocumentos,
                "Cargando documentos",
                () -> service.listarDocumentos(session, idSolicitud),
                lista -> documentos.setAll(lista),
                error -> Errores.mostrar("Error", "Cargar documentos", error));
    }
}
