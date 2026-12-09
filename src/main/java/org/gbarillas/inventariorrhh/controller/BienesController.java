package org.gbarillas.inventariorrhh.controller;

import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.BienItem;
import org.gbarillas.inventariorrhh.model.HistorialVerificacionItem;
import org.gbarillas.inventariorrhh.model.ReporteItem;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.security.Sesion;
import org.gbarillas.inventariorrhh.service.BienesService;
import org.gbarillas.inventariorrhh.service.BienesService.ResumenBienes;
import org.gbarillas.inventariorrhh.service.BienesService.ValidationException;
import org.gbarillas.inventariorrhh.service.ExcelExportService;
import org.gbarillas.inventariorrhh.util.Alertas;
import org.gbarillas.inventariorrhh.util.DatosPrueba;
import org.gbarillas.inventariorrhh.util.Errores;
import org.gbarillas.inventariorrhh.util.Moneda;
import org.gbarillas.inventariorrhh.util.SceneManager;
import org.gbarillas.inventariorrhh.util.Tareas;

/**
 * Controller de la pantalla de Control y Verificación de Bienes Patrimoniales.
 */
public class BienesController {

    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML private BorderPane rootPane;
    @FXML private Label lblUsuarioHeader;

    @FXML private Label lblTotalBienes;
    @FXML private Label lblEncontrados;
    @FXML private Label lblFaltantes;
    @FXML private Label lblPendientes;
    @FXML private Label lblValorTotal;

    @FXML private TextField txtBuscar;
    @FXML private ComboBox<String> cmbFiltroEstado;

    @FXML private TableView<BienItem> tableBienes;
    @FXML private TableColumn<BienItem, String> colNoBien;
    @FXML private TableColumn<BienItem, String> colDenominacion;
    @FXML private TableColumn<BienItem, String> colSerie;
    @FXML private TableColumn<BienItem, String> colValor;
    @FXML private TableColumn<BienItem, String> colVerificacion;
    @FXML private TableColumn<BienItem, String> colEstadoFisico;
    @FXML private TableColumn<BienItem, String> colFechaVerif;
    @FXML private TableColumn<BienItem, String> colObservaciones;
    @FXML private Label lblDetalleDescripcion;

    @FXML private Label lblBienSeleccionado;
    @FXML private ComboBox<String> cmbResultadoVerif;
    @FXML private Label lblEstadoFisico;
    @FXML private ComboBox<String> cmbEstadoFisico;
    @FXML private TextField txtObservacionesVerif;
    @FXML private Label lblReporteFalta;
    @FXML private ComboBox<String> cmbReporteFalta;

    @FXML private VBox boxHistorial;
    @FXML private Label lblTituloHistorial;
    @FXML private TableView<HistorialVerificacionItem> tableHistorial;
    @FXML private TableColumn<HistorialVerificacionItem, String> colHFecha;
    @FXML private TableColumn<HistorialVerificacionItem, String> colHVerif;
    @FXML private TableColumn<HistorialVerificacionItem, String> colHEstado;
    @FXML private TableColumn<HistorialVerificacionItem, String> colHPersona;
    @FXML private TableColumn<HistorialVerificacionItem, String> colHUsuario;
    @FXML private TableColumn<HistorialVerificacionItem, String> colHObs;

    private BienesService bienesService;
    private ExcelExportService excelExportService;
    private UserSession currentSession;

    private final ObservableList<BienItem> listaBienes = FXCollections.observableArrayList();
    private FilteredList<BienItem> listaFiltrada;
    private List<ReporteItem> reportesFaltaDisponibles = new ArrayList<>();

    private record DatosBienes(List<BienItem> bienes, List<ReporteItem> reportesFalta) {}

    @FXML
    private void initialize() {
        currentSession = Sesion.get().getUserSession();
        if (currentSession == null) {
            Alertas.error("Error de Sesión", "No hay una sesión activa.");
            return;
        }

        lblUsuarioHeader.setText("Usuario: " + currentSession.getUsername()
                + " (" + currentSession.getRole().getDatabaseValue() + ")"
                + DatosPrueba.sufijoModoPrueba(currentSession));

        try {
            Db db = new Db(AppConfig.load());
            this.bienesService = new BienesService(db);
            this.excelExportService = new ExcelExportService();
        } catch (RuntimeException ex) {
            Errores.mostrar("Error de configuración", "Inicializar Bienes Patrimoniales", ex);
            return;
        }

        configurarTablaPrincipal();
        configurarTablaHistorial();
        configurarCombos();

        cargarDatos();
    }

    private void configurarCombos() {
        cmbFiltroEstado.setItems(FXCollections.observableArrayList("TODOS", "PENDIENTE", "ENCONTRADO", "FALTANTE"));
        cmbFiltroEstado.setValue("TODOS");
        cmbFiltroEstado.valueProperty().addListener((obs, oldVal, newVal) -> aplicarFiltro());

        cmbResultadoVerif.setItems(FXCollections.observableArrayList("ENCONTRADO", "FALTANTE"));
        cmbResultadoVerif.setValue("ENCONTRADO");

        cmbEstadoFisico.setItems(FXCollections.observableArrayList("BUEN_ESTADO", "EN_CAJA", "REGULAR", "MAL_ESTADO"));
        cmbEstadoFisico.setValue("BUEN_ESTADO");

        cmbResultadoVerif.valueProperty().addListener((obs, oldVal, resultado) -> {
            boolean esEncontrado = "ENCONTRADO".equals(resultado);
            lblEstadoFisico.setVisible(esEncontrado);
            lblEstadoFisico.setManaged(esEncontrado);
            cmbEstadoFisico.setVisible(esEncontrado);
            cmbEstadoFisico.setManaged(esEncontrado);

            lblReporteFalta.setVisible(!esEncontrado);
            lblReporteFalta.setManaged(!esEncontrado);
            cmbReporteFalta.setVisible(!esEncontrado);
            cmbReporteFalta.setManaged(!esEncontrado);
        });

        txtBuscar.textProperty().addListener((obs, oldVal, newVal) -> aplicarFiltro());
    }

    private void configurarTablaPrincipal() {
        colNoBien.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getNoBien(), currentSession)));
        colDenominacion.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getDenominacion(), currentSession)));
        colSerie.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getNoSerie(), currentSession)));
        colValor.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.moneda(c.getValue().getValor(), currentSession)));

        colVerificacion.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getVerificacion(), currentSession)));
        colVerificacion.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().removeAll("state-success", "state-danger", "state-warning", "text-bold");
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item);
                    switch (item) {
                        case "ENCONTRADO" -> getStyleClass().addAll("state-success", "text-bold");
                        case "FALTANTE" -> getStyleClass().addAll("state-danger", "text-bold");
                        default -> getStyleClass().addAll("state-warning", "text-bold");
                    }
                }
            }
        });

        colEstadoFisico.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getEstadoFisico(), currentSession)));
        colFechaVerif.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getFechaVerificacion() != null
                        ? c.getValue().getFechaVerificacion().format(FMT_FECHA) : null, currentSession)));
        colObservaciones.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getObservaciones(), currentSession)));

        listaFiltrada = new FilteredList<>(listaBienes, p -> true);
        SortedList<BienItem> sortedList = new SortedList<>(listaFiltrada);
        sortedList.comparatorProperty().bind(tableBienes.comparatorProperty());
        tableBienes.setItems(sortedList);

        tableBienes.getSelectionModel().selectedItemProperty().addListener((obs, oldSelection, bien) -> {
            if (bien != null) {
                lblBienSeleccionado.setText("Bien: " + bien.getNoBien() + " — " + bien.getDenominacion());
                lblDetalleDescripcion.setText("Descripción oficial: " + bien.getDescripcion());

                if ("FALTANTE".equals(bien.getVerificacion())) {
                    cmbResultadoVerif.setValue("FALTANTE");
                } else {
                    cmbResultadoVerif.setValue("ENCONTRADO");
                    if (!bien.getEstadoFisico().equals("—")) {
                        cmbEstadoFisico.setValue(bien.getEstadoFisico());
                    }
                }
            } else {
                lblBienSeleccionado.setText("Ningún bien seleccionado");
                lblDetalleDescripcion.setText("Seleccione un bien de la lista para ver su descripción oficial o registrar verificación.");
            }
        });

        tableBienes.setPlaceholder(new Label("No se encontraron bienes con los criterios de búsqueda."));
    }

    private void configurarTablaHistorial() {
        colHFecha.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getFechaVerificacion().format(FMT_FECHA), currentSession)));
        colHVerif.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getVerificacion(), currentSession)));
        colHEstado.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getEstadoFisico(), currentSession)));
        colHPersona.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getPersonaVerifico(), currentSession)));
        colHUsuario.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getUsuarioRegistro(), currentSession)));
        colHObs.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getObservaciones() + (c.getValue().getIdReporte() != null
                        ? " [Reporte #" + c.getValue().getIdReporte() + "]" : ""), currentSession)));
        tableHistorial.setPlaceholder(new Label("Este bien no tiene revisiones físicas previas registradas."));
    }

    private void cargarDatos() {
        if (esEnmascarado()) {
            listaBienes.clear();
            reportesFaltaDisponibles = List.of();
            actualizarResumen(List.of());
            cmbReporteFalta.setItems(FXCollections.observableArrayList(
                    "(No disponible en el modo de prueba)"));
            cmbReporteFalta.getSelectionModel().select(0);
            tableBienes.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            aplicarFiltro();
            return;
        }
        Tareas.ejecutarCompartido(
                rootPane,
                "Cargar bienes patrimoniales",
                () -> new DatosBienes(
                        bienesService.listarBienes(currentSession),
                        bienesService.listarReportesFaltaActivos(currentSession)
                ),
                datos -> {
                    listaBienes.setAll(datos.bienes());
                    actualizarResumen(datos.bienes());

                    reportesFaltaDisponibles = datos.reportesFalta();
                    ObservableList<String> opciones = FXCollections.observableArrayList();
                    opciones.add("(Generar nuevo reporte de falta automáticamente)");
                    for (ReporteItem rep : reportesFaltaDisponibles) {
                        opciones.add(rep.toString());
                    }
                    cmbReporteFalta.setItems(opciones);
                    cmbReporteFalta.getSelectionModel().select(0);
                    aplicarFiltro();
                },
                error -> Errores.mostrar("Error al cargar bienes patrimoniales", "Cargar bienes y reportes FALTA", error)
        );
    }

    private boolean esEnmascarado() {
        return currentSession != null && currentSession.isMasked();
    }

    private void actualizarResumen(List<BienItem> bienes) {
        if (esEnmascarado()) {
            lblTotalBienes.setText(DatosPrueba.MASCARA);
            lblEncontrados.setText(DatosPrueba.MASCARA);
            lblFaltantes.setText(DatosPrueba.MASCARA);
            lblPendientes.setText(DatosPrueba.MASCARA);
            lblValorTotal.setText(DatosPrueba.MONEDA_MASCARA);
            return;
        }
        ResumenBienes r = bienesService.calcularResumen(bienes, currentSession);
        lblTotalBienes.setText(String.valueOf(r.total));
        lblEncontrados.setText(String.valueOf(r.encontrados));
        lblFaltantes.setText(String.valueOf(r.faltantes));
        lblPendientes.setText(String.valueOf(r.pendientes));
        lblValorTotal.setText(Moneda.formatear(r.valorTotal, esEnmascarado()));
    }

    private void aplicarFiltro() {
        if (listaFiltrada == null) return;
        String texto = txtBuscar.getText() != null ? txtBuscar.getText().toLowerCase().strip() : "";
        String estado = cmbFiltroEstado.getValue();

        listaFiltrada.setPredicate(bien -> {
            boolean coincideEstado = true;
            if (estado != null && !"TODOS".equals(estado)) {
                coincideEstado = estado.equals(bien.getVerificacion());
            }

            if (!coincideEstado) return false;
            if (texto.isBlank()) return true;

            return bien.getNoBien().toLowerCase().contains(texto)
                    || bien.getDenominacion().toLowerCase().contains(texto)
                    || bien.getNoSerie().toLowerCase().contains(texto)
                    || bien.getDescripcion().toLowerCase().contains(texto);
        });
    }

    @FXML
    private void onRegistrarVerificacion(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        BienItem seleccionado = tableBienes.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            Alertas.info("Bien requerido", "Seleccione un bien de la tabla para registrar su verificación física.");
            return;
        }

        String resultado = cmbResultadoVerif.getValue();
        String estadoFisico = cmbEstadoFisico.getValue();
        String observaciones = txtObservacionesVerif.getText();

        Integer idReporteExistente = null;
        if ("FALTANTE".equals(resultado)) {
            int idxReporte = cmbReporteFalta.getSelectionModel().getSelectedIndex();
            if (idxReporte > 0 && idxReporte - 1 < reportesFaltaDisponibles.size()) {
                idReporteExistente = reportesFaltaDisponibles.get(idxReporte - 1).getIdReporte();
            }
        }

        String msgConfirmacion = "ENCONTRADO".equals(resultado)
                ? "¿Desea registrar el bien No. " + seleccionado.getNoBien() + " como ENCONTRADO en estado " + estadoFisico + "?"
                : "⚠ ADVERTENCIA: El bien No. " + seleccionado.getNoBien() + " se registrará como FALTANTE.\n"
                + (idReporteExistente != null ? "Se enlazará al Reporte #" + idReporteExistente + "." : "Se creará automáticamente un nuevo reporte de tipo FALTA.");

        boolean confirmar = Alertas.confirmar("Confirmar Verificación Física", msgConfirmacion);
        if (!confirmar) return;

        String noBien = seleccionado.getNoBien();
        Integer reporteFinal = idReporteExistente;

        Tareas.ejecutarExclusivo(
                rootPane,
                "Registrar verificación física",
                () -> bienesService.registrarVerificacion(
                        currentSession, noBien, resultado, estadoFisico, observaciones, reporteFinal),
                idVerif -> {
                    Alertas.info("Verificación Registrada", "✔ Verificación física #" + idVerif + " guardada exitosamente en el sistema.");
                    txtObservacionesVerif.clear();
                    cargarDatos();
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.info("Validación requerida", ve.getMessage());
                    } else {
                        Errores.mostrar("Error al registrar verificación", "Registrar verificación de bien", error);
                    }
                }
        );
    }

    @FXML
    private void onVerHistorialBien(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        BienItem seleccionado = tableBienes.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            Alertas.info("Bien requerido", "Seleccione un bien para consultar su historial de revisiones.");
            return;
        }

        String noBien = seleccionado.getNoBien();
        String denominacion = seleccionado.getDenominacion();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Consultar historial de bien",
                () -> bienesService.listarHistorialBien(noBien, currentSession),
                historial -> {
                    tableHistorial.setItems(FXCollections.observableArrayList(historial));
                    lblTituloHistorial.setText("Historial de Revisiones del Bien No. " + noBien + " (" + denominacion + ")");
                    boxHistorial.setVisible(true);
                    boxHistorial.setManaged(true);
                },
                error -> Errores.mostrar("Error al consultar historial", "Listar historial de bien", error)
        );
    }

    @FXML
    private void onCerrarHistorial(ActionEvent event) {
        boxHistorial.setVisible(false);
        boxHistorial.setManaged(false);
    }

    @FXML
    private void onRefrescar(ActionEvent event) {
        cargarDatos();
    }

    @FXML
    private void onExportarExcel(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_EXPORTACION_BLOQUEADA);
            return;
        }
        if (listaFiltrada == null || listaFiltrada.isEmpty()) {
            Alertas.error("Sin datos", "No hay bienes visibles para exportar.");
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Guardar Inventario de Bienes Patrimoniales");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Libro de Excel (*.xlsx)", "*.xlsx"));
        fileChooser.setInitialFileName("Bienes_Patrimoniales_RRHH_" + LocalDate.now() + ".xlsx");

        Stage stage = (Stage) lblUsuarioHeader.getScene().getWindow();
        File archivo = fileChooser.showSaveDialog(stage);
        if (archivo == null) return;

        List<BienItem> snapshot = List.copyOf(listaFiltrada);
        Tareas.ejecutarExclusivo(
                rootPane,
                "Exportar bienes patrimoniales a Excel",
                () -> {
                    excelExportService.exportarBienes(snapshot, archivo);
                    return snapshot.size();
                },
                cantidad -> Alertas.info("Exportación Exitosa",
                        "Se exportaron " + cantidad + " bienes a:\n" + archivo.getAbsolutePath()),
                error -> Errores.mostrar("Error al exportar", "Exportar bienes a Excel", error)
        );
    }

    @FXML
    private void onVolver(ActionEvent event) {
        Stage stage = (Stage) lblUsuarioHeader.getScene().getWindow();
        SceneManager.switchScene(stage, "principal.fxml", "Inventario RR.HH. — Congreso de la República");
    }
}
