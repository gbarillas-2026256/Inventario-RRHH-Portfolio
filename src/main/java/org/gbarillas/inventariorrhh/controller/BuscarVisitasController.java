package org.gbarillas.inventariorrhh.controller;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.ComprobanteDocumento;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.model.VisitaResumen;
import org.gbarillas.inventariorrhh.security.Sesion;
import org.gbarillas.inventariorrhh.service.ExcelExportService;
import org.gbarillas.inventariorrhh.service.VisitaService;
import org.gbarillas.inventariorrhh.service.VisitaService.ValidationException;
import org.gbarillas.inventariorrhh.util.Alertas;
import org.gbarillas.inventariorrhh.util.ComprobanteTemporal;
import org.gbarillas.inventariorrhh.util.DatosPrueba;
import org.gbarillas.inventariorrhh.util.Errores;
import org.gbarillas.inventariorrhh.util.SceneManager;
import org.gbarillas.inventariorrhh.util.Tareas;

/**
 * Controller de la pantalla de Búsqueda y Consulta de Visitas.
 */
public class BuscarVisitasController {

    private static final DateTimeFormatter FMT_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML private BorderPane rootPane;
    @FXML private Label lblUsuarioHeader;

    @FXML private DatePicker dpFechaInicio;
    @FXML private DatePicker dpFechaFin;
    @FXML private TextField txtBusqueda;

    @FXML private TableView<VisitaResumen> tableVisitas;
    @FXML private TableColumn<VisitaResumen, String> colId;
    @FXML private TableColumn<VisitaResumen, String> colFecha;
    @FXML private TableColumn<VisitaResumen, String> colEmpleado;
    @FXML private TableColumn<VisitaResumen, String> colNombre;
    @FXML private TableColumn<VisitaResumen, String> colRenglon;
    @FXML private TableColumn<VisitaResumen, String> colUbicacion;
    @FXML private TableColumn<VisitaResumen, String> colAtendio;
    @FXML private TableColumn<VisitaResumen, String> colCarnets;
    @FXML private TableColumn<VisitaResumen, String> colComprobante;

    @FXML private Label lblResultados;
    @FXML private Label lblVisitaSeleccionada;
    @FXML private Button btnExportarExcel;

    private VisitaService visitaService;
    private ExcelExportService excelExportService;
    private UserSession currentSession;

    @FXML
    private void initialize() {
        currentSession = Sesion.get().getUserSession();
        if (currentSession == null) {
            Alertas.error("Error de Sesión", "No hay una sesión activa.");
            return;
        }

        lblUsuarioHeader.setText("Usuario: " + currentSession.getUsername()
                + DatosPrueba.sufijoModoPrueba(currentSession));

        try {
            Db db = new Db(AppConfig.load());
            this.visitaService = new VisitaService(db);
            this.excelExportService = new ExcelExportService();
        } catch (RuntimeException ex) {
            Errores.mostrar("Error de configuración", "Inicializar Búsqueda de Visitas", ex);
            return;
        }

        colId.setCellValueFactory(cell ->
                new SimpleStringProperty(DatosPrueba.numero(cell.getValue().getIdVisita(), currentSession)));
        colFecha.setCellValueFactory(cell ->
                new SimpleStringProperty(DatosPrueba.texto(
                        cell.getValue().getFechaVisita().format(FMT_FECHA), currentSession)));
        colEmpleado.setCellValueFactory(cell ->
                new SimpleStringProperty(DatosPrueba.texto(cell.getValue().getEmpleadoId(), currentSession)));
        colNombre.setCellValueFactory(cell ->
                new SimpleStringProperty(DatosPrueba.texto(cell.getValue().getNombreCompleto(), currentSession)));
        colRenglon.setCellValueFactory(cell ->
                new SimpleStringProperty(DatosPrueba.texto(cell.getValue().getRenglon(), currentSession)));
        colUbicacion.setCellValueFactory(cell ->
                new SimpleStringProperty(DatosPrueba.texto(cell.getValue().getUbicacionFisica(), currentSession)));
        colAtendio.setCellValueFactory(cell ->
                new SimpleStringProperty(DatosPrueba.texto(cell.getValue().getAtendio(), currentSession)));
        colCarnets.setCellValueFactory(cell ->
                new SimpleStringProperty(DatosPrueba.texto(
                        cell.getValue().getCodigosCarnet(), currentSession)));

        colComprobante.setCellValueFactory(cell ->
                new SimpleStringProperty(DatosPrueba.texto(
                        cell.getValue().isTieneComprobante() ? "✓ Firmado" : "⚠ Pendiente", currentSession)));
        colComprobante.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    if (item.contains("✓")) {
                        setStyle("-fx-background-color: #c8e6c9; -fx-text-fill: #1b5e20; "
                                + "-fx-font-weight: bold; -fx-alignment: CENTER; -fx-background-radius: 4;");
                    } else {
                        setStyle("-fx-background-color: #fff9c4; -fx-text-fill: #f57f17; "
                                + "-fx-font-weight: bold; -fx-alignment: CENTER; -fx-background-radius: 4;");
                    }
                }
            }
        });

        tableVisitas.setPlaceholder(
                new Label(esEnmascarado()
                        ? DatosPrueba.TEXTO_DATOS_OCULTOS
                        : "Use los filtros para buscar visitas registradas."));

        tableVisitas.setRowFactory(tv -> {
            TableRow<VisitaResumen> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (!row.isEmpty()) {
                    VisitaResumen item = row.getItem();
                    lblVisitaSeleccionada.setText(
                            "#" + DatosPrueba.numero(item.getIdVisita(), currentSession)
                                    + " — " + DatosPrueba.texto(item.getNombreCompleto(), currentSession));
                    if (event.getClickCount() == 2 && item.isTieneComprobante()) {
                        onVerComprobante(null);
                    }
                }
            });
            return row;
        });

        dpFechaInicio.setValue(LocalDate.now());
        dpFechaFin.setValue(LocalDate.now());

        buscarVisitas(LocalDate.now(), LocalDate.now(), null);
    }

    private boolean esEnmascarado() {
        return currentSession != null && currentSession.isMasked();
    }

    @FXML
    private void onBuscarVisitas(ActionEvent event) {
        LocalDate inicio = dpFechaInicio.getValue();
        LocalDate fin = dpFechaFin.getValue();

        if (inicio == null || fin == null) {
            Alertas.info("Fechas requeridas",
                    "Seleccione las fechas de inicio y fin para buscar.");
            return;
        }

        if (inicio.isAfter(fin)) {
            Alertas.info("Rango inválido",
                    "La fecha de inicio no puede ser posterior a la fecha de fin.");
            return;
        }

        String texto = txtBusqueda.getText();
        lblResultados.setText("Buscando…");
        buscarVisitas(inicio, fin, texto);
    }

    private void buscarVisitas(LocalDate inicio, LocalDate fin, String texto) {
        if (esEnmascarado()) {
            tableVisitas.setItems(FXCollections.observableArrayList());
            tableVisitas.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            lblVisitaSeleccionada.setText("Ninguna");
            lblResultados.setText("Los datos de visitas no están disponibles en el modo de prueba.");
            return;
        }
        Tareas.ejecutarExclusivo(
                rootPane,
                "Buscar visitas",
                () -> visitaService.buscarVisitas(inicio, fin, texto, currentSession),
                resultados -> {
                    tableVisitas.setItems(FXCollections.observableArrayList(resultados));
                    lblVisitaSeleccionada.setText("Ninguna");
                    int total = resultados.size();
                    long pendientes = resultados.stream()
                            .filter(v -> !v.isTieneComprobante()).count();
                    lblResultados.setText(total + " visita(s) encontrada(s)"
                            + (pendientes > 0 ? " · " + pendientes + " sin comprobante" : " · Todas firmadas"));
                },
                error -> {
                    lblResultados.setText("Error al buscar visitas.");
                    Errores.mostrar("Error al buscar visitas", "Buscar visitas en MySQL", error);
                }
        );
    }

    @FXML
    private void onAdjuntarComprobante(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        VisitaResumen seleccionada = tableVisitas.getSelectionModel().getSelectedItem();
        if (seleccionada == null) {
            Alertas.info("Seleccione una Visita",
                    "Haga clic sobre una visita en la tabla para adjuntarle su comprobante firmado.");
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Seleccionar Comprobante Firmado (JPG o PNG)");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(
                        "Imágenes de Comprobante (*.jpg, *.jpeg, *.png)",
                        "*.jpg", "*.jpeg", "*.png"));

        Stage stage = (Stage) tableVisitas.getScene().getWindow();
        File archivo = fileChooser.showOpenDialog(stage);
        if (archivo == null) {
            return;
        }

        int idVisita = seleccionada.getIdVisita();
        Path rutaArchivo = archivo.toPath();
        String nombreArchivo = archivo.getName();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Adjuntar comprobante firmado",
                () -> {
                    byte[] bytes = Files.readAllBytes(rutaArchivo);
                    int docId = visitaService.adjuntarComprobante(
                            currentSession, idVisita, nombreArchivo, bytes);
                    return new int[]{docId, bytes.length};
                },
                res -> {
                    Alertas.info("Comprobante Guardado",
                            "El comprobante firmado de la visita #" + idVisita
                                    + " fue registrado con éxito (Documento #" + res[0]
                                    + ", " + (res[1] / 1024) + " KB).");
                    onBuscarVisitas(null);
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.error("Validación de Comprobante", ve.getMessage());
                    } else {
                        Errores.mostrar("Error al guardar comprobante", "Adjuntar comprobante", error);
                    }
                }
        );
    }

    @FXML
    private void onVerComprobante(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        VisitaResumen seleccionada = tableVisitas.getSelectionModel().getSelectedItem();
        if (seleccionada == null) {
            Alertas.info("Seleccione una Visita",
                    "Haga clic sobre una visita en la tabla para visualizar su comprobante.");
            return;
        }

        if (!seleccionada.isTieneComprobante()) {
            Alertas.info("Sin Comprobante",
                    "La visita #" + seleccionada.getIdVisita()
                            + " aún no cuenta con comprobante firmado adjunto.\n"
                            + "Puede adjuntarlo usando el botón '📎 Adjuntar Comprobante Firmado'.");
            return;
        }

        int idVisita = seleccionada.getIdVisita();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Abrir comprobante firmado",
                () -> {
                    Optional<ComprobanteDocumento> docOpt = visitaService.obtenerComprobanteVisita(idVisita, currentSession);
                    if (docOpt.isEmpty()) {
                        return null;
                    }
                    ComprobanteDocumento doc = docOpt.get();
                    Path tempFile = ComprobanteTemporal.crearArchivoTemporal(
                            idVisita, doc.getTipoMime(), doc.getImagen());
                    ComprobanteTemporal.abrirEnVisor(tempFile);
                    return tempFile;
                },
                tempFile -> {
                    if (tempFile == null) {
                        Alertas.info("No encontrado",
                                "No se encontró el archivo del comprobante en la base de datos.");
                    }
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.error("Validación", ve.getMessage());
                    } else {
                        Errores.mostrar("Error al abrir comprobante", "Ver comprobante", error);
                    }
                }
        );
    }

    @FXML
    private void onExportarExcel(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_EXPORTACION_BLOQUEADA);
            return;
        }
        ObservableList<VisitaResumen> items = tableVisitas.getItems();
        if (items == null || items.isEmpty()) {
            Alertas.error("Sin datos", "No hay visitas visibles en la tabla para exportar.");
            return;
        }

        LocalDate inicio = dpFechaInicio.getValue();
        LocalDate fin = dpFechaFin.getValue();
        String texto = txtBusqueda.getText();
        DateTimeFormatter fmtDia = DateTimeFormatter.ofPattern("dd/MM/yyyy");

        StringBuilder criterio = new StringBuilder();
        if (inicio != null && fin != null) {
            criterio.append("DEL ").append(inicio.format(fmtDia))
                    .append(" AL ").append(fin.format(fmtDia));
        }
        if (texto != null && !texto.isBlank()) {
            if (criterio.length() > 0) criterio.append(" · ");
            criterio.append("FILTRO: ").append(texto.strip());
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Guardar Reporte de Visitas y Entregas en Excel");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Libro de Excel (*.xlsx)", "*.xlsx"));
        fileChooser.setInitialFileName("REPORTE DE VISITAS Y ENTREGAS - " + LocalDate.now() + ".xlsx");

        Stage stage = (Stage) tableVisitas.getScene().getWindow();
        File archivo = fileChooser.showSaveDialog(stage);
        if (archivo == null) {
            return;
        }

        List<VisitaResumen> snapshot = List.copyOf(items);
        String criterioFinal = criterio.toString();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Exportar visitas a Excel",
                () -> {
                    excelExportService.exportarVisitas(snapshot, criterioFinal, archivo);
                    return snapshot.size();
                },
                cantidad -> Alertas.info("Exportación Exitosa",
                        "Se exportaron " + cantidad + " registro(s) a:\n" + archivo.getAbsolutePath()),
                error -> Errores.mostrar("Error al exportar", "Exportar visitas a Excel", error)
        );
    }

    @FXML
    private void onVolver(ActionEvent event) {
        Stage stage = (Stage) tableVisitas.getScene().getWindow();
        SceneManager.switchScene(stage, "principal.fxml",
                "Inventario RR.HH. — Congreso de la República");
    }
}
