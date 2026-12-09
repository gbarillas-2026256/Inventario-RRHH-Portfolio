package org.gbarillas.inventariorrhh.controller;

import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.HistorialEstadoItem;
import org.gbarillas.inventariorrhh.model.ReporteDetalladoItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.security.Sesion;
import org.gbarillas.inventariorrhh.service.ExcelExportService;
import org.gbarillas.inventariorrhh.service.ReportesService;
import org.gbarillas.inventariorrhh.service.ReportesService.ResumenReportes;
import org.gbarillas.inventariorrhh.service.ReportesService.ValidationException;
import org.gbarillas.inventariorrhh.util.Alertas;
import org.gbarillas.inventariorrhh.util.DatosPrueba;
import org.gbarillas.inventariorrhh.util.Errores;
import org.gbarillas.inventariorrhh.util.SceneManager;
import org.gbarillas.inventariorrhh.util.Tareas;

/**
 * Controlador de la vista de Gestión y Auditoría de Reportes con Estado.
 */
public class ReportesController {

    private static final DateTimeFormatter FMT_FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML private BorderPane rootPane;
    @FXML private Label lblUsuarioHeader;
    @FXML private Label lblKpiTotal;
    @FXML private Label lblKpiPendientes;
    @FXML private Label lblKpiObservados;
    @FXML private Label lblKpiAprobados;

    @FXML private TabPane tabPaneReportes;

    @FXML private ComboBox<String> cmbFiltroEstado;
    @FXML private ComboBox<String> cmbFiltroTipo;
    @FXML private TextField txtBuscar;
    @FXML private Button btnExportarExcel;
    @FXML private Button btnExportarFicha;

    @FXML private TableView<ReporteDetalladoItem> tblReportes;
    @FXML private TableColumn<ReporteDetalladoItem, String> colId;
    @FXML private TableColumn<ReporteDetalladoItem, String> colTipo;
    @FXML private TableColumn<ReporteDetalladoItem, String> colTitulo;
    @FXML private TableColumn<ReporteDetalladoItem, String> colEstado;
    @FXML private TableColumn<ReporteDetalladoItem, String> colPeriodo;
    @FXML private TableColumn<ReporteDetalladoItem, String> colEmisor;
    @FXML private TableColumn<ReporteDetalladoItem, String> colFechaEnvio;
    @FXML private TableColumn<ReporteDetalladoItem, String> colCambios;

    @FXML private Label lblDetalleId;
    @FXML private Label lblDetalleEstadoBadge;
    @FXML private Label lblDetalleTitulo;
    @FXML private Label lblDetalleMeta;
    @FXML private TextArea txtDetalleDescripcion;

    @FXML private VBox pnlAccionesEstado;
    @FXML private TextField txtComentarioEstado;
    @FXML private Button btnAprobar;
    @FXML private Button btnObservar;
    @FXML private Button btnReabrir;
    @FXML private Label lblAvisoRol;

    @FXML private TableView<HistorialEstadoItem> tblHistorial;
    @FXML private TableColumn<HistorialEstadoItem, String> colHistFecha;
    @FXML private TableColumn<HistorialEstadoItem, String> colHistTransicion;
    @FXML private TableColumn<HistorialEstadoItem, String> colHistUsuario;
    @FXML private TableColumn<HistorialEstadoItem, String> colHistComentario;

    @FXML private ComboBox<String> cmbNuevoTipo;
    @FXML private TextField txtNuevoTitulo;
    @FXML private Label lblPeriodoInicio;
    @FXML private DatePicker dtNuevoPeriodoInicio;
    @FXML private Label lblPeriodoFin;
    @FXML private DatePicker dtNuevoPeriodoFin;
    @FXML private TextArea txtNuevaDescripcion;

    private ReportesService reportesService;
    private ExcelExportService excelExportService;
    private UserSession sesionActual;

    private final ObservableList<ReporteDetalladoItem> masterList = FXCollections.observableArrayList();
    private FilteredList<ReporteDetalladoItem> filteredList;
    private final ObservableList<HistorialEstadoItem> historialList = FXCollections.observableArrayList();
    private final AtomicInteger seqHistorial = new AtomicInteger();

    @FXML
    public void initialize() {
        this.sesionActual = Sesion.get().getUserSession();
        if (this.sesionActual == null) {
            Alertas.error("Error de Sesión", "No hay una sesión activa.");
            return;
        }

        try {
            Db db = new Db(AppConfig.load());
            this.reportesService = new ReportesService(db);
            this.excelExportService = new ExcelExportService();
        } catch (RuntimeException ex) {
            Errores.mostrar("Error de configuración", "Inicializar Gestión de Reportes", ex);
            return;
        }

        configurarEncabezadoUsuario();
        configurarFiltros();
        configurarTablaReportes();
        configurarTablaHistorial();
        configurarFormularioNuevo();
        deshabilitarPanelAcciones();

        cargarReportes(null);
    }

    private void configurarEncabezadoUsuario() {
        String nombre = (sesionActual.isMasked() || sesionActual.getPersonName() == null)
                ? sesionActual.getUsername() : sesionActual.getPersonName();
        lblUsuarioHeader.setText(String.format("Usuario: %s (%s)%s", nombre,
                sesionActual.getRole().getDatabaseValue(),
                DatosPrueba.sufijoModoPrueba(sesionActual)));

        boolean puedeAprobar = sesionActual.getRole() == Role.MANAGER || sesionActual.getRole() == Role.DEVELOPER;
        if (puedeAprobar) {
            lblAvisoRol.setText("Perfil con autorización de Encargado/Desarrollador para resolver incidencias.");
        } else {
            lblAvisoRol.setText("Perfil Operador: Puede registrar reportes y subsanar los observados.");
        }
    }

    private void configurarFiltros() {
        cmbFiltroEstado.setItems(FXCollections.observableArrayList("TODOS", "PENDIENTE", "OBSERVADO", "APROBADO"));
        cmbFiltroEstado.setValue("TODOS");

        cmbFiltroTipo.setItems(FXCollections.observableArrayList("TODOS", "DIARIO", "MENSUAL", "FALLA", "FALTA", "OTRO"));
        cmbFiltroTipo.setValue("TODOS");

        filteredList = new FilteredList<>(masterList, p -> true);

        cmbFiltroEstado.valueProperty().addListener((obs, oldVal, newVal) -> aplicarFiltrosLocales());
        cmbFiltroTipo.valueProperty().addListener((obs, oldVal, newVal) -> aplicarFiltrosLocales());
        txtBuscar.textProperty().addListener((obs, oldVal, newVal) -> aplicarFiltrosLocales());
    }

    private void configurarTablaReportes() {
        colId.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.numero(c.getValue().getIdReporte(), sesionActual)));
        colTipo.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getTipoReporte(), sesionActual)));
        colTitulo.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getTitulo(), sesionActual)));
        colEstado.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getEstado(), sesionActual)));
        colPeriodo.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getPeriodoTexto(), sesionActual)));
        colEmisor.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getNombreEmisor(), sesionActual)));
        colFechaEnvio.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getFechaEnvio() != null
                        ? c.getValue().getFechaEnvio().format(FMT_FECHA_HORA) : null, sesionActual)
        ));
        colCambios.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.numero(c.getValue().getTotalCambios(), sesionActual)));

        colEstado.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String estado, boolean empty) {
                super.updateItem(estado, empty);
                if (empty || estado == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(estado);
                    switch (estado) {
                        case "APROBADO" -> setStyle(
                                "-fx-background-color: #c8e6c9; -fx-text-fill: #1b5e20; -fx-font-weight: bold; "
                                        + "-fx-alignment: CENTER; -fx-background-radius: 4;"
                        );
                        case "OBSERVADO" -> setStyle(
                                "-fx-background-color: #ffe0b2; -fx-text-fill: #e65100; -fx-font-weight: bold; "
                                        + "-fx-alignment: CENTER; -fx-background-radius: 4;"
                        );
                        default -> setStyle(
                                "-fx-background-color: #fff9c4; -fx-text-fill: #f57f17; -fx-font-weight: bold; "
                                        + "-fx-alignment: CENTER; -fx-background-radius: 4;"
                        );
                    }
                }
            }
        });

        SortedList<ReporteDetalladoItem> sortedList = new SortedList<>(filteredList);
        sortedList.comparatorProperty().bind(tblReportes.comparatorProperty());
        tblReportes.setItems(sortedList);

        tblReportes.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            mostrarDetalleReporte(newSel);
        });
    }

    private void configurarTablaHistorial() {
        colHistFecha.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getFechaCambio() != null
                        ? c.getValue().getFechaCambio().format(FMT_FECHA_HORA) : null, sesionActual)
        ));
        colHistTransicion.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getTransicionTexto(), sesionActual)));
        colHistUsuario.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getNombreUsuario() + " (" + c.getValue().getRolUsuario() + ")",
                        sesionActual)
        ));
        colHistComentario.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getComentario(), sesionActual)));

        tblHistorial.setItems(historialList);
    }

    private void configurarFormularioNuevo() {
        cmbNuevoTipo.setItems(FXCollections.observableArrayList("DIARIO", "MENSUAL", "FALLA", "FALTA", "OTRO"));
        cmbNuevoTipo.setValue("MENSUAL");

        cmbNuevoTipo.valueProperty().addListener((obs, oldVal, newVal) -> {
            boolean esPeriodico = "DIARIO".equals(newVal) || "MENSUAL".equals(newVal);
            lblPeriodoInicio.setVisible(esPeriodico);
            dtNuevoPeriodoInicio.setVisible(esPeriodico);
            lblPeriodoFin.setVisible(esPeriodico);
            dtNuevoPeriodoFin.setVisible(esPeriodico);

            if ("DIARIO".equals(newVal)) {
                dtNuevoPeriodoInicio.setValue(LocalDate.now());
                dtNuevoPeriodoFin.setValue(LocalDate.now());
            } else if ("MENSUAL".equals(newVal)) {
                LocalDate hoy = LocalDate.now();
                dtNuevoPeriodoInicio.setValue(hoy.withDayOfMonth(1));
                dtNuevoPeriodoFin.setValue(hoy.withDayOfMonth(hoy.lengthOfMonth()));
            }
        });

        LocalDate hoy = LocalDate.now();
        dtNuevoPeriodoInicio.setValue(hoy.withDayOfMonth(1));
        dtNuevoPeriodoFin.setValue(hoy.withDayOfMonth(hoy.lengthOfMonth()));
    }

    private void cargarReportes(Integer idSeleccionar) {
        if (esEnmascarado()) {
            masterList.clear();
            lblKpiTotal.setText(DatosPrueba.MASCARA);
            lblKpiPendientes.setText(DatosPrueba.MASCARA);
            lblKpiObservados.setText(DatosPrueba.MASCARA);
            lblKpiAprobados.setText(DatosPrueba.MASCARA);
            tblReportes.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            aplicarFiltrosLocales();
            deshabilitarPanelAcciones();
            return;
        }
        Tareas.ejecutarCompartido(
                rootPane,
                "Cargar bandeja de reportes",
                () -> reportesService.listarReportes("TODOS", "TODOS", null, sesionActual),
                lista -> {
                    masterList.setAll(lista);

                    ResumenReportes resumen = reportesService.calcularResumen(lista);
                    lblKpiTotal.setText(String.valueOf(resumen.total()));
                    lblKpiPendientes.setText(String.valueOf(resumen.pendientes()));
                    lblKpiObservados.setText(String.valueOf(resumen.observados()));
                    lblKpiAprobados.setText(String.valueOf(resumen.aprobados()));

                    aplicarFiltrosLocales();

                    if (idSeleccionar != null) {
                        for (ReporteDetalladoItem item : masterList) {
                            if (item.getIdReporte() == idSeleccionar) {
                                tblReportes.getSelectionModel().select(item);
                                tblReportes.scrollTo(item);
                                break;
                            }
                        }
                    }
                },
                error -> Errores.mostrar("Error al cargar reportes", "Listar reportes", error)
        );
    }

    private boolean esEnmascarado() {
        return sesionActual != null && sesionActual.isMasked();
    }

    private void aplicarFiltrosLocales() {
        String estadoSel = cmbFiltroEstado.getValue();
        String tipoSel = cmbFiltroTipo.getValue();
        String texto = txtBuscar.getText() != null ? txtBuscar.getText().trim().toLowerCase() : "";

        filteredList.setPredicate(item -> {
            if (estadoSel != null && !"TODOS".equals(estadoSel) && !estadoSel.equalsIgnoreCase(item.getEstado())) {
                return false;
            }
            if (tipoSel != null && !"TODOS".equals(tipoSel) && !tipoSel.equalsIgnoreCase(item.getTipoReporte())) {
                return false;
            }
            if (!texto.isEmpty()) {
                String idStr = String.valueOf(item.getIdReporte());
                String tit = item.getTitulo().toLowerCase();
                String desc = item.getDescripcion().toLowerCase();
                String emi = item.getNombreEmisor().toLowerCase();
                return idStr.contains(texto) || tit.contains(texto) || desc.contains(texto) || emi.contains(texto);
            }
            return true;
        });
    }

    private void mostrarDetalleReporte(ReporteDetalladoItem item) {
        if (esEnmascarado()) {
            deshabilitarPanelAcciones();
            return;
        }
        if (item == null) {
            deshabilitarPanelAcciones();
            return;
        }

        lblDetalleId.setText(String.format("Reporte #%d · Tipo: %s", item.getIdReporte(), item.getTipoReporte()));
        lblDetalleTitulo.setText(item.getTitulo());
        lblDetalleMeta.setText(String.format("Emisor: %s | Período: %s | Envío: %s",
                item.getNombreEmisor(),
                item.getPeriodoTexto(),
                item.getFechaEnvio() != null ? item.getFechaEnvio().format(FMT_FECHA_HORA) : "—"));
        txtDetalleDescripcion.setText(item.getDescripcion());

        lblDetalleEstadoBadge.setText(item.getEstado());
        switch (item.getEstado()) {
            case "APROBADO" -> lblDetalleEstadoBadge.setStyle(
                    "-fx-background-color: #2e7d32; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 3 8; -fx-background-radius: 4;"
            );
            case "OBSERVADO" -> lblDetalleEstadoBadge.setStyle(
                    "-fx-background-color: #e65100; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 3 8; -fx-background-radius: 4;"
            );
            default -> lblDetalleEstadoBadge.setStyle(
                    "-fx-background-color: #f57f17; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 3 8; -fx-background-radius: 4;"
            );
        }

        txtComentarioEstado.clear();

        boolean puedeAprobar = sesionActual != null
                && (sesionActual.getRole() == Role.MANAGER || sesionActual.getRole() == Role.DEVELOPER);

        if ("PENDIENTE".equals(item.getEstado())) {
            btnAprobar.setDisable(!puedeAprobar);
            btnObservar.setDisable(!puedeAprobar);
            btnReabrir.setDisable(true);
            txtComentarioEstado.setDisable(!puedeAprobar);
        } else if ("OBSERVADO".equals(item.getEstado())) {
            btnAprobar.setDisable(true);
            btnObservar.setDisable(true);
            btnReabrir.setDisable(false);
            txtComentarioEstado.setDisable(false);
        } else {
            btnAprobar.setDisable(true);
            btnObservar.setDisable(true);
            btnReabrir.setDisable(true);
            txtComentarioEstado.setDisable(true);
        }

        cargarHistorial(item.getIdReporte());
    }

    private void deshabilitarPanelAcciones() {
        lblDetalleId.setText(esEnmascarado()
                ? "Datos ocultos en el modo de prueba"
                : "Seleccione un reporte de la tabla");
        lblDetalleEstadoBadge.setText("—");
        lblDetalleEstadoBadge.setStyle("-fx-background-color: #cfd8dc; -fx-text-fill: #37474f; -fx-padding: 3 8; -fx-background-radius: 4;");
        lblDetalleTitulo.setText("");
        lblDetalleMeta.setText("");
        txtDetalleDescripcion.clear();
        txtComentarioEstado.clear();
        btnAprobar.setDisable(true);
        btnObservar.setDisable(true);
        btnReabrir.setDisable(true);
        txtComentarioEstado.setDisable(true);
        historialList.clear();
    }

    private void cargarHistorial(int idReporte) {
        historialList.clear();
        if (esEnmascarado()) {
            return;
        }
        Tareas.ejecutarUltimo(
                seqHistorial,
                "Cargar historial de reporte",
                () -> reportesService.listarHistorialReporte(idReporte, sesionActual),
                lista -> historialList.setAll(lista),
                error -> Errores.mostrar("Error al cargar historial", "Listar historial de reporte", error)
        );
    }

    @FXML
    private void onRefrescar(ActionEvent event) {
        ReporteDetalladoItem seleccionado = tblReportes.getSelectionModel().getSelectedItem();
        cargarReportes(seleccionado != null ? seleccionado.getIdReporte() : null);
    }

    @FXML
    private void onAprobarReporte(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        ReporteDetalladoItem seleccionado = tblReportes.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            Alertas.error("Aviso", "Debe seleccionar un reporte para aprobar.");
            return;
        }

        boolean ok = Alertas.confirmar(
                "Confirmación de Aprobación",
                "¿Está seguro de APROBAR el reporte #" + seleccionado.getIdReporte() + "?\n\n"
                        + "Una vez aprobado, el reporte se considera definitivo e inmutable según las reglas de auditoría."
        );
        if (!ok) return;

        int idReporte = seleccionado.getIdReporte();
        String comentario = txtComentarioEstado.getText();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Aprobar reporte",
                () -> {
                    reportesService.aprobarReporte(sesionActual, idReporte, comentario);
                    return null;
                },
                ignored -> {
                    Alertas.info("Reporte Aprobado", "El reporte #" + idReporte + " ha sido APROBADO exitosamente.");
                    cargarReportes(idReporte);
                },
                error -> {
                    if (error instanceof ValidationException || error instanceof SecurityException) {
                        Alertas.error("Validación", error.getMessage());
                    } else {
                        Errores.mostrar("Error de Base de Datos", "Aprobar reporte", error);
                    }
                }
        );
    }

    @FXML
    private void onObservarReporte(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        ReporteDetalladoItem seleccionado = tblReportes.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            Alertas.error("Aviso", "Debe seleccionar un reporte para observar.");
            return;
        }

        String comentario = txtComentarioEstado.getText();
        if (comentario == null || comentario.isBlank()) {
            Alertas.error("Comentario Obligatorio", "Debe ingresar una justificación o comentario indicando qué debe subsanarse.");
            txtComentarioEstado.requestFocus();
            return;
        }

        boolean ok = Alertas.confirmar(
                "Observar Reporte",
                "¿Marcar el reporte #" + seleccionado.getIdReporte() + " como OBSERVADO?\n\n"
                        + "El emisor deberá realizar las aclaraciones correspondientes antes de una nueva revisión."
        );
        if (!ok) return;

        int idReporte = seleccionado.getIdReporte();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Observar reporte",
                () -> {
                    reportesService.observarReporte(sesionActual, idReporte, comentario);
                    return null;
                },
                ignored -> {
                    Alertas.info("Reporte Observado", "El reporte #" + idReporte + " ha sido marcado como OBSERVADO.");
                    cargarReportes(idReporte);
                },
                error -> {
                    if (error instanceof ValidationException || error instanceof SecurityException) {
                        Alertas.error("Validación", error.getMessage());
                    } else {
                        Errores.mostrar("Error de Base de Datos", "Observar reporte", error);
                    }
                }
        );
    }

    @FXML
    private void onReabrirReporte(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        ReporteDetalladoItem seleccionado = tblReportes.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            Alertas.error("Aviso", "Debe seleccionar un reporte para subsanar.");
            return;
        }

        String comentario = txtComentarioEstado.getText();
        if (comentario == null || comentario.isBlank()) {
            Alertas.error("Corrección Obligatoria", "Debe ingresar el detalle de la corrección o justificación realizada.");
            txtComentarioEstado.requestFocus();
            return;
        }

        boolean ok = Alertas.confirmar(
                "Subsanar y Reabrir",
                "¿Enviar la corrección del reporte #" + seleccionado.getIdReporte() + " para volver a ponerlo PENDIENTE de aprobación?"
        );
        if (!ok) return;

        int idReporte = seleccionado.getIdReporte();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Reabrir reporte observado",
                () -> {
                    reportesService.reabrirReporte(sesionActual, idReporte, comentario);
                    return null;
                },
                ignored -> {
                    Alertas.info("Reporte Corregido", "El reporte #" + idReporte + " ha retornado a estado PENDIENTE.");
                    cargarReportes(idReporte);
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.error("Validación", ve.getMessage());
                    } else {
                        Errores.mostrar("Error de Base de Datos", "Reabrir reporte", error);
                    }
                }
        );
    }

    @FXML
    private void onGuardarNuevoReporte(ActionEvent event) {
        String tipo = cmbNuevoTipo.getValue();
        String titulo = txtNuevoTitulo.getText();
        String descripcion = txtNuevaDescripcion.getText();
        LocalDate inicio = dtNuevoPeriodoInicio.getValue();
        LocalDate fin = dtNuevoPeriodoFin.getValue();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Crear reporte",
                () -> reportesService.crearReporte(sesionActual, tipo, titulo, descripcion, inicio, fin),
                nuevoId -> {
                    String mensaje = esEnmascarado()
                            ? "Se ha registrado con éxito el reporte en estado PENDIENTE."
                            : "Se ha registrado con éxito el reporte #" + nuevoId + " en estado PENDIENTE.";
                    Alertas.info("Reporte Creado", mensaje);
                    onLimpiarNuevo(null);
                    tabPaneReportes.getSelectionModel().select(0);
                    cargarReportes(nuevoId);
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.error("Validación", ve.getMessage());
                    } else {
                        Errores.mostrar("Error de Base de Datos", "Crear reporte", error);
                    }
                }
        );
    }

    @FXML
    private void onLimpiarNuevo(ActionEvent event) {
        cmbNuevoTipo.setValue("MENSUAL");
        txtNuevoTitulo.clear();
        txtNuevaDescripcion.clear();
        LocalDate hoy = LocalDate.now();
        dtNuevoPeriodoInicio.setValue(hoy.withDayOfMonth(1));
        dtNuevoPeriodoFin.setValue(hoy.withDayOfMonth(hoy.lengthOfMonth()));
    }

    @FXML
    private void onExportarFichaReporte(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_EXPORTACION_BLOQUEADA);
            return;
        }
        ReporteDetalladoItem seleccionado = tblReportes.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            Alertas.error("Aviso", "Debe seleccionar un reporte para exportar su ficha individual.");
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Guardar Ficha de Reporte en Excel");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Libro de Excel (*.xlsx)", "*.xlsx"));
        fileChooser.setInitialFileName("Ficha_Reporte_" + seleccionado.getIdReporte() + "_" + LocalDate.now() + ".xlsx");

        Stage stage = (Stage) tblReportes.getScene().getWindow();
        File archivo = fileChooser.showSaveDialog(stage);
        if (archivo == null) return;

        int idReporte = seleccionado.getIdReporte();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Exportar ficha de reporte a Excel",
                () -> {
                    List<HistorialEstadoItem> historial = reportesService.listarHistorialReporte(idReporte);
                    excelExportService.exportarFichaReporte(seleccionado, historial, archivo);
                    return null;
                },
                ignored -> Alertas.info("Exportación Exitosa",
                        "Ficha del reporte #" + idReporte + " exportada a:\n" + archivo.getAbsolutePath()),
                error -> Errores.mostrar("Error al exportar", "Exportar ficha de reporte", error)
        );
    }

    @FXML
    private void onExportarExcel(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_EXPORTACION_BLOQUEADA);
            return;
        }
        List<ReporteDetalladoItem> itemsParaExportar = filteredList;
        if (itemsParaExportar.isEmpty()) {
            Alertas.error("Sin datos", "No hay reportes visibles en la tabla para exportar.");
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Guardar Bandeja de Reportes en Excel");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Libro de Excel (*.xlsx)", "*.xlsx"));
        fileChooser.setInitialFileName("Bandeja_Reportes_RRHH_" + LocalDate.now() + ".xlsx");

        Stage stage = (Stage) tblReportes.getScene().getWindow();
        File archivo = fileChooser.showSaveDialog(stage);
        if (archivo == null) return;

        List<ReporteDetalladoItem> snapshot = List.copyOf(itemsParaExportar);
        Tareas.ejecutarExclusivo(
                rootPane,
                "Exportar bandeja de reportes a Excel",
                () -> {
                    excelExportService.exportarReportes(snapshot, archivo);
                    return snapshot.size();
                },
                cantidad -> Alertas.info("Exportación Exitosa",
                        "Se exportaron " + cantidad + " reportes a:\n" + archivo.getAbsolutePath()),
                error -> Errores.mostrar("Error al exportar", "Exportar bandeja de reportes", error)
        );
    }

    @FXML
    private void onVolver(ActionEvent event) {
        Stage stage = (Stage) lblUsuarioHeader.getScene().getWindow();
        SceneManager.switchScene(stage, "principal.fxml", "Sistema de Inventario — Recursos Humanos");
    }
}
