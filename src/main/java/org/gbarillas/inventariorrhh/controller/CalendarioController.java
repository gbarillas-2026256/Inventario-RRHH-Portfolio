package org.gbarillas.inventariorrhh.controller;

import java.io.File;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.EventoCalendarioItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.ShiftAttendant;
import org.gbarillas.inventariorrhh.model.SolicitudAusenciaItem;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.repository.CalendarioRepository;
import org.gbarillas.inventariorrhh.security.Sesion;
import org.gbarillas.inventariorrhh.service.CalendarioService;
import org.gbarillas.inventariorrhh.service.ExcelExportService;
import org.gbarillas.inventariorrhh.service.TurnoService;
import org.gbarillas.inventariorrhh.util.Alertas;
import org.gbarillas.inventariorrhh.util.DatosPrueba;
import org.gbarillas.inventariorrhh.util.Errores;
import org.gbarillas.inventariorrhh.util.SceneManager;
import org.gbarillas.inventariorrhh.util.Tareas;

/**
 * Controlador del módulo de Calendario Institucional, Ausencias y Vacaciones.
 */
public class CalendarioController {

    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FMT_FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Locale LOCALE_ES = Locale.of("es", "GT");

    @FXML private BorderPane rootPane;
    @FXML private Label lblUsuarioHeader;
    @FXML private TabPane tabPaneCalendario;

    @FXML private Label lblMesAnio;
    @FXML private GridPane gridDiasSemana;
    @FXML private GridPane gridCalendario;
    @FXML private Label lblDetalleDia;
    @FXML private Label lblDetalleEventos;
    @FXML private VBox pnlDetalleDia;

    @FXML private ComboBox<String> cmbPersona;
    @FXML private ComboBox<String> cmbTipoSolicitud;
    @FXML private Label lblDiasHabiles;
    @FXML private DatePicker dtInicioAusencia;
    @FXML private DatePicker dtFinAusencia;
    @FXML private TextArea txtMotivoAusencia;
    @FXML private TextField txtDocumentoRef;

    @FXML private ComboBox<String> cmbFiltroEstadoSol;
    @FXML private ComboBox<String> cmbFiltroPersonaSol;

    @FXML private TableView<SolicitudAusenciaItem> tblSolicitudes;
    @FXML private TableColumn<SolicitudAusenciaItem, String> colSolId;
    @FXML private TableColumn<SolicitudAusenciaItem, String> colSolPersona;
    @FXML private TableColumn<SolicitudAusenciaItem, String> colSolTipo;
    @FXML private TableColumn<SolicitudAusenciaItem, String> colSolInicio;
    @FXML private TableColumn<SolicitudAusenciaItem, String> colSolFin;
    @FXML private TableColumn<SolicitudAusenciaItem, String> colSolDias;
    @FXML private TableColumn<SolicitudAusenciaItem, String> colSolEstado;
    @FXML private TableColumn<SolicitudAusenciaItem, String> colSolFechaReg;

    @FXML private VBox pnlAccionesSolicitud;
    @FXML private TextField txtObservacionesSol;
    @FXML private Button btnAprobarSol;
    @FXML private Button btnRechazarSol;
    @FXML private Button btnCancelarSol;

    @FXML private Tab tabAdminEventos;
    @FXML private TextField txtTituloEvento;
    @FXML private ComboBox<String> cmbTipoEvento;
    @FXML private TextField txtAplicaA;
    @FXML private DatePicker dtInicioEvento;
    @FXML private DatePicker dtFinEvento;
    @FXML private TextArea txtDescEvento;
    @FXML private Button btnGuardarEvento;
    @FXML private Button btnEliminarEvento;

    @FXML private TableView<EventoCalendarioItem> tblEventos;
    @FXML private TableColumn<EventoCalendarioItem, String> colEvtId;
    @FXML private TableColumn<EventoCalendarioItem, String> colEvtTitulo;
    @FXML private TableColumn<EventoCalendarioItem, String> colEvtTipo;
    @FXML private TableColumn<EventoCalendarioItem, String> colEvtInicio;
    @FXML private TableColumn<EventoCalendarioItem, String> colEvtFin;
    @FXML private TableColumn<EventoCalendarioItem, String> colEvtAplica;
    @FXML private TableColumn<EventoCalendarioItem, String> colEvtCreador;

    private CalendarioService calService;
    private ExcelExportService excelExportService;
    private UserSession sesionActual;
    private YearMonth mesActual;
    private List<ShiftAttendant> listaPersonal = new ArrayList<>();

    private final ObservableList<SolicitudAusenciaItem> solicitudesList = FXCollections.observableArrayList();
    private final ObservableList<EventoCalendarioItem> eventosList = FXCollections.observableArrayList();

    private List<EventoCalendarioItem> eventosMes = new ArrayList<>();
    private List<SolicitudAusenciaItem> ausenciasMes = new ArrayList<>();

    private Integer eventoEditandoId = null;
    private boolean actualizandoFiltros = false;
    private final AtomicInteger seqDiasHabiles = new AtomicInteger();
    private final Set<Integer> aniosVerificados = new HashSet<>();

    private record DatosMes(List<EventoCalendarioItem> eventos, List<SolicitudAusenciaItem> ausencias) {}

    @FXML
    public void initialize() {
        this.sesionActual = Sesion.get().getUserSession();
        if (this.sesionActual == null) {
            Alertas.error("Error de Sesión", "No hay una sesión activa.");
            return;
        }

        Db db;
        try {
            db = new Db(AppConfig.load());
        } catch (RuntimeException ex) {
            Errores.mostrar("Error de configuración", "Inicializar Calendario", ex);
            return;
        }

        CalendarioRepository repo = new CalendarioRepository(db);
        this.calService = new CalendarioService(repo);
        this.excelExportService = new ExcelExportService();
        this.mesActual = YearMonth.now();

        configurarEncabezado();
        configurarPermisosRol();
        configurarTablasSolicitudes();
        configurarTablasEventos();
        configurarFormularios();
        configurarFiltrosSolicitudes();
        construirEncabezadosSemana();

        cargarPersonal(db);
        renderizarMes();
        cargarSolicitudes();
    }

    private void configurarEncabezado() {
        String nombre = (sesionActual.isMasked() || sesionActual.getPersonName() == null)
                ? sesionActual.getUsername() : sesionActual.getPersonName();
        lblUsuarioHeader.setText("Usuario: " + nombre + " ("
                + sesionActual.getRole().getDatabaseValue() + ")"
                + DatosPrueba.sufijoModoPrueba(sesionActual));
    }

    private void configurarPermisosRol() {
        boolean esAdmin = esAdmin();
        if (!esAdmin) {
            tabPaneCalendario.getTabs().remove(tabAdminEventos);
            cmbPersona.setDisable(true);
        }
        btnAprobarSol.setDisable(!esAdmin);
        btnRechazarSol.setDisable(!esAdmin);
    }

    private void configurarFormularios() {
        List<String> tiposSolicitud = new ArrayList<>(List.of(
                "VACACIONES", "SUSPENSION", "PERMISO_CON_GOCE", "PERMISO_SIN_GOCE"));
        if (sesionActual.getRole() == Role.OPERATOR) {
            tiposSolicitud.remove("SUSPENSION");
        }
        cmbTipoSolicitud.setItems(FXCollections.observableArrayList(tiposSolicitud));
        cmbTipoSolicitud.setValue("VACACIONES");

        cmbFiltroEstadoSol.setItems(FXCollections.observableArrayList(
                "TODOS", "PENDIENTE", "APROBADA", "RECHAZADA", "CANCELADA"));
        cmbFiltroEstadoSol.setValue("TODOS");

        cmbFiltroPersonaSol.setItems(FXCollections.observableArrayList("TODOS"));
        cmbFiltroPersonaSol.setValue("TODOS");

        cmbTipoEvento.setItems(FXCollections.observableArrayList(
                "FERIADO_NACIONAL", "ASUETO_CONGRESO", "FERIA_LOCAL", "EVENTO_INSTITUCIONAL"));
        cmbTipoEvento.setValue("FERIADO_NACIONAL");

        dtInicioAusencia.valueProperty().addListener((o, ov, nv) -> calcularDiasHabiles());
        dtFinAusencia.valueProperty().addListener((o, ov, nv) -> calcularDiasHabiles());
    }

    private void cargarPersonal(Db db) {
        if (esEnmascarado()) {
            listaPersonal = List.of();
            cmbPersona.setItems(FXCollections.observableArrayList());
            cmbFiltroPersonaSol.setItems(FXCollections.observableArrayList("TODOS"));
            cmbFiltroPersonaSol.setValue("TODOS");
            return;
        }
        TurnoService turnoService = new TurnoService(db);
        Tareas.ejecutarCompartido(
                rootPane,
                "Cargar catálogo de personal",
                () -> turnoService.listarPersonalTurno(sesionActual),
                personal -> {
                    listaPersonal = personal;
                    List<String> opciones = new ArrayList<>();
                    for (ShiftAttendant p : listaPersonal) {
                        opciones.add(p.getPersonId() + " — " + p.getFullName());
                    }
                    actualizandoFiltros = true;
                    try {
                        String selActual = cmbFiltroPersonaSol.getValue();
                        cmbPersona.setItems(FXCollections.observableArrayList(opciones));
                        ObservableList<String> filtroOpts = FXCollections.observableArrayList(opciones);
                        filtroOpts.addFirst("TODOS");
                        cmbFiltroPersonaSol.setItems(filtroOpts);
                        cmbFiltroPersonaSol.setValue(
                                selActual != null && filtroOpts.contains(selActual) ? selActual : "TODOS");
                    } finally {
                        actualizandoFiltros = false;
                    }
                    if (sesionActual.getRole() == Role.OPERATOR) {
                        seleccionarPersonaPropia();
                    }
                },
                error -> Errores.mostrar("Error", "No se pudo cargar el catálogo de personal", error)
        );
    }

    private void configurarFiltrosSolicitudes() {
        cmbFiltroEstadoSol.valueProperty().addListener((o, ov, nv) -> {
            if (!actualizandoFiltros) cargarSolicitudes();
        });
        cmbFiltroPersonaSol.valueProperty().addListener((o, ov, nv) -> {
            if (!actualizandoFiltros) cargarSolicitudes();
        });
    }

    private void construirEncabezadosSemana() {
        String[] dias = {"Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"};
        for (int i = 0; i < 7; i++) {
            Label lbl = new Label(dias[i]);
            lbl.setMaxWidth(Double.MAX_VALUE);
            lbl.setAlignment(Pos.CENTER);
            lbl.getStyleClass().add("calendar-weekday");
            gridDiasSemana.add(lbl, i, 0);
        }
    }

    private void renderizarMes() {
        YearMonth mesObjetivo = mesActual;
        String nombreMes = mesObjetivo.getMonth().getDisplayName(TextStyle.FULL, LOCALE_ES);
        lblMesAnio.setText(nombreMes.substring(0, 1).toUpperCase() + nombreMes.substring(1) + " " + mesObjetivo.getYear());

        if (esEnmascarado()) {
            eventosMes = List.of();
            ausenciasMes = List.of();
            eventosList.clear();
            pintarGrillaMes(mesObjetivo);
            return;
        }

        final int anioObjetivo = mesObjetivo.getYear();
        final boolean debeSembrar = esAdmin() && !aniosVerificados.contains(anioObjetivo);

        Tareas.ejecutarCompartido(
                rootPane,
                "Cargar calendario del mes",
                () -> {
                    if (debeSembrar) {
                        calService.sembrarPredeterminados(sesionActual, anioObjetivo, false);
                    }
                    return new DatosMes(
                            calService.listarEventos(mesObjetivo.getMonthValue(), anioObjetivo, sesionActual),
                            calService.listarAusenciasMes(mesObjetivo.getMonthValue(), anioObjetivo, sesionActual)
                    );
                },
                datos -> {
                    if (debeSembrar) {
                        aniosVerificados.add(anioObjetivo);
                    }
                    eventosMes = datos.eventos();
                    ausenciasMes = datos.ausencias();
                    eventosList.setAll(datos.eventos());
                    pintarGrillaMes(mesObjetivo);
                },
                error -> {
                    eventosMes = new ArrayList<>();
                    ausenciasMes = new ArrayList<>();
                    eventosList.clear();
                    pintarGrillaMes(mesObjetivo);
                    Errores.mostrar("Error de Calendario", "Cargar datos del mes", error);
                }
        );
    }

    private boolean esEnmascarado() {
        return sesionActual != null && sesionActual.isMasked();
    }

    private boolean esAdmin() {
        return sesionActual.getRole() == Role.MANAGER || sesionActual.getRole() == Role.DEVELOPER;
    }

    private void pintarGrillaMes(YearMonth mesPintar) {
        gridCalendario.getChildren().clear();

        LocalDate primerDia = mesPintar.atDay(1);
        int diaInicio = primerDia.getDayOfWeek().getValue() - 1;
        int diasEnMes = mesPintar.lengthOfMonth();
        LocalDate hoy = LocalDate.now();

        int dia = 1;
        for (int fila = 0; fila < 6; fila++) {
            for (int col = 0; col < 7; col++) {
                VBox celda = new VBox(2);
                celda.setPadding(new Insets(3, 4, 3, 4));
                celda.setAlignment(Pos.TOP_LEFT);
                celda.getStyleClass().add("calendar-cell");

                int indiceDia = fila * 7 + col;

                if (indiceDia >= diaInicio && dia <= diasEnMes) {
                    LocalDate fechaCelda = mesPintar.atDay(dia);

                    Label lblDia = new Label(String.valueOf(dia));
                    lblDia.getStyleClass().add("calendar-day-number");

                    if (fechaCelda.equals(hoy)) {
                        celda.getStyleClass().add("calendar-cell-today");
                        lblDia.getStyleClass().add("calendar-day-number-today");
                    } else if (col == 5 || col == 6) {
                        celda.getStyleClass().add("calendar-cell-weekend");
                        lblDia.getStyleClass().add("calendar-day-number-weekend");
                    }

                    String claseEvento = claseCeldaPorFecha(fechaCelda);
                    if (claseEvento != null) {
                        celda.getStyleClass().add(claseEvento);
                    }

                    celda.getChildren().add(lblDia);

                    for (EventoCalendarioItem evt : eventosMes) {
                        if (evt.contieneAlDia(fechaCelda)) {
                            String tooltip = evt.getTitulo() + "\n" + evt.getTipoEventoTexto();
                            if (!evt.getDescripcion().isEmpty()) {
                                tooltip += "\n" + evt.getDescripcion();
                            }
                            celda.getChildren().add(crearBadge(
                                    evt.getTitulo(),
                                    colorPorTipoEvento(evt.getTipoEvento()),
                                    colorTextoPorTipoEvento(evt.getTipoEvento()),
                                    tooltip));
                        }
                    }

                    for (SolicitudAusenciaItem aus : ausenciasMes) {
                        if (aus.contieneAlDia(fechaCelda)) {
                            String color = "VACACIONES".equals(aus.getTipoSolicitud()) ? "#2e7d32" : "#6a1b9a";
                            String tooltip = aus.getNombrePersona() + "\n"
                                    + aus.getTipoSolicitudTexto()
                                    + " (" + aus.getDiasHabiles() + " días hábiles)";
                            celda.getChildren().add(crearBadge(
                                    aus.getNombrePersona(), color, "white", tooltip));
                        }
                    }

                    final int diaFinal = dia;
                    celda.setOnMouseClicked(e -> mostrarDetalleDia(mesPintar.atDay(diaFinal)));

                    dia++;
                } else {
                    celda.getStyleClass().add("calendar-cell-empty");
                }

                gridCalendario.add(celda, col, fila);
            }
        }
    }

    private String claseCeldaPorFecha(LocalDate fecha) {
        String tipo = null;
        for (EventoCalendarioItem evt : eventosMes) {
            if (evt.contieneAlDia(fecha)
                    && (tipo == null || prioridadTipo(evt.getTipoEvento()) < prioridadTipo(tipo))) {
                tipo = evt.getTipoEvento();
            }
        }
        for (SolicitudAusenciaItem aus : ausenciasMes) {
            if (aus.contieneAlDia(fecha)) {
                String tipoAusencia = "VACACIONES".equals(aus.getTipoSolicitud())
                        ? "VACACIONES" : "PERMISO";
                if (tipo == null || prioridadTipo(tipoAusencia) < prioridadTipo(tipo)) {
                    tipo = tipoAusencia;
                }
            }
        }
        if (tipo == null) {
            return null;
        }
        return switch (tipo) {
            case "FERIADO_NACIONAL" -> "calendar-cell-feriado";
            case "ASUETO_CONGRESO" -> "calendar-cell-asueto";
            case "FERIA_LOCAL" -> "calendar-cell-feria";
            case "EVENTO_INSTITUCIONAL" -> "calendar-cell-evento";
            case "VACACIONES" -> "calendar-cell-vacaciones";
            case "PERMISO" -> "calendar-cell-permiso";
            default -> null;
        };
    }

    private int prioridadTipo(String tipo) {
        return switch (tipo) {
            case "FERIADO_NACIONAL" -> 1;
            case "ASUETO_CONGRESO" -> 2;
            case "FERIA_LOCAL" -> 3;
            case "EVENTO_INSTITUCIONAL" -> 4;
            case "VACACIONES" -> 5;
            case "PERMISO" -> 6;
            default -> 99;
        };
    }

    private Label crearBadge(String texto, String colorFondo, String colorTexto, String tooltip) {
        String textoCorto = texto.length() > 18 ? texto.substring(0, 16) + "…" : texto;
        Label badge = new Label(textoCorto);
        badge.setMaxWidth(Double.MAX_VALUE);
        badge.setStyle("-fx-background-color: " + colorFondo + "; -fx-text-fill: " + colorTexto
                + "; -fx-font-size: 9px; -fx-padding: 1 4; -fx-background-radius: 3;");
        if (tooltip != null && !tooltip.isBlank()) {
            Tooltip tip = new Tooltip(tooltip);
            tip.setWrapText(true);
            tip.setMaxWidth(320);
            badge.setTooltip(tip);
        }
        return badge;
    }

    private String colorPorTipoEvento(String tipo) {
        return switch (tipo) {
            case "FERIADO_NACIONAL" -> "#c62828";
            case "ASUETO_CONGRESO" -> "#e65100";
            case "FERIA_LOCAL" -> "#f9a825";
            case "EVENTO_INSTITUCIONAL" -> "#1565c0";
            default -> "#757575";
        };
    }

    private String colorTextoPorTipoEvento(String tipo) {
        return "FERIA_LOCAL".equals(tipo) ? "#3e2723" : "white";
    }

    private void mostrarDetalleDia(LocalDate fecha) {
        DayOfWeek dow = fecha.getDayOfWeek();
        String nombreDia = dow.getDisplayName(TextStyle.FULL, LOCALE_ES);
        lblDetalleDia.setText(nombreDia.substring(0, 1).toUpperCase() + nombreDia.substring(1) + " " + fecha.format(FMT_FECHA));

        StringBuilder sb = new StringBuilder();

        for (EventoCalendarioItem evt : eventosMes) {
            if (evt.contieneAlDia(fecha)) {
                sb.append("🏛 ").append(evt.getTipoEventoTexto()).append(": ").append(evt.getTitulo());
                if (!evt.getDescripcion().isEmpty()) {
                    sb.append(" — ").append(evt.getDescripcion());
                }
                sb.append("\n");
            }
        }

        for (SolicitudAusenciaItem aus : ausenciasMes) {
            if (aus.contieneAlDia(fecha)) {
                sb.append("👤 ").append(aus.getNombrePersona()).append(" — ")
                        .append(aus.getTipoSolicitudTexto())
                        .append(" (").append(aus.getDiasHabiles()).append(" días hábiles)\n");
            }
        }

        if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
            sb.append("📅 Fin de semana — No laborable\n");
        }

        lblDetalleEventos.setText(sb.length() > 0 ? sb.toString().strip() : "Sin eventos para esta fecha.");
    }

    @FXML
    private void onMesAnterior(ActionEvent event) {
        mesActual = mesActual.minusMonths(1);
        renderizarMes();
    }

    @FXML
    private void onMesSiguiente(ActionEvent event) {
        mesActual = mesActual.plusMonths(1);
        renderizarMes();
    }

    @FXML
    private void onIrHoy(ActionEvent event) {
        mesActual = YearMonth.now();
        renderizarMes();
    }

    private void configurarTablasSolicitudes() {
        colSolId.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.numero(c.getValue().getIdSolicitud(), sesionActual)));
        colSolPersona.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getNombrePersona(), sesionActual)));
        colSolTipo.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getTipoSolicitudTexto(), sesionActual)));
        colSolInicio.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getFechaInicio() != null
                        ? c.getValue().getFechaInicio().format(FMT_FECHA) : null, sesionActual)));
        colSolFin.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getFechaFin() != null
                        ? c.getValue().getFechaFin().format(FMT_FECHA) : null, sesionActual)));
        colSolDias.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.numero(c.getValue().getDiasHabiles(), sesionActual)));
        colSolFechaReg.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getFechaRegistro() != null
                        ? c.getValue().getFechaRegistro().format(FMT_FECHA_HORA) : null, sesionActual)));

        colSolEstado.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getEstado(), sesionActual)));
        colSolEstado.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String estado, boolean empty) {
                super.updateItem(estado, empty);
                if (empty || estado == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(estado);
                    setStyle(switch (estado) {
                        case "APROBADA" -> "-fx-background-color: #c8e6c9; -fx-text-fill: #1b5e20; -fx-font-weight: bold; -fx-alignment: CENTER;";
                        case "RECHAZADA" -> "-fx-background-color: #ffcdd2; -fx-text-fill: #b71c1c; -fx-font-weight: bold; -fx-alignment: CENTER;";
                        case "CANCELADA" -> "-fx-background-color: #cfd8dc; -fx-text-fill: #37474f; -fx-font-weight: bold; -fx-alignment: CENTER;";
                        default -> "-fx-background-color: #fff9c4; -fx-text-fill: #f57f17; -fx-font-weight: bold; -fx-alignment: CENTER;";
                    });
                }
            }
        });

        tblSolicitudes.setItems(solicitudesList);
    }

    private void cargarSolicitudes() {
        if (esEnmascarado()) {
            solicitudesList.clear();
            return;
        }
        Integer idPersonaFiltro = obtenerIdPersonaDeFiltro(cmbFiltroPersonaSol);
        String estadoFiltro = cmbFiltroEstadoSol.getValue();

        Tareas.ejecutarCompartido(
                rootPane,
                "Cargar solicitudes de ausencia",
                () -> calService.listarSolicitudes(sesionActual, idPersonaFiltro, estadoFiltro, null, null),
                lista -> solicitudesList.setAll(lista),
                error -> Errores.mostrar("Error", "No se pudieron cargar las solicitudes", error)
        );
    }

    private void calcularDiasHabiles() {
        if (esEnmascarado()) {
            seqDiasHabiles.incrementAndGet();
            lblDiasHabiles.setText(DatosPrueba.MASCARA);
            return;
        }
        LocalDate inicio = dtInicioAusencia.getValue();
        LocalDate fin = dtFinAusencia.getValue();
        if (inicio == null || fin == null || fin.isBefore(inicio)) {
            seqDiasHabiles.incrementAndGet();
            lblDiasHabiles.setText("—");
            return;
        }

        lblDiasHabiles.setText("…");
        Tareas.ejecutarUltimo(
                seqDiasHabiles,
                "Calcular días hábiles",
                () -> calService.contarDiasHabiles(inicio, fin),
                dias -> lblDiasHabiles.setText(String.valueOf(dias)),
                error -> {
                    lblDiasHabiles.setText("?");
                    Errores.registrar("Calcular días hábiles", error);
                }
        );
    }

    @FXML
    private void onRegistrarSolicitud(ActionEvent event) {
        Integer idPersona = obtenerIdPersonaDeCombo(cmbPersona);
        if (idPersona == null) {
            Alertas.error("Validación", "Debe seleccionar una persona.");
            return;
        }
        String tipo = cmbTipoSolicitud.getValue();
        LocalDate inicio = dtInicioAusencia.getValue();
        LocalDate fin = dtFinAusencia.getValue();

        if (inicio == null || fin == null) {
            Alertas.error("Validación", "Debe seleccionar las fechas de inicio y fin.");
            return;
        }

        String motivo = txtMotivoAusencia.getText();
        String docRef = txtDocumentoRef.getText();
        String diasTexto = lblDiasHabiles.getText();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Registrar solicitud de ausencia",
                () -> calService.solicitarAusencia(sesionActual, idPersona, tipo, inicio, fin, motivo, docRef),
                id -> {
                    String mensaje = esEnmascarado()
                            ? "Se registró la solicitud en estado PENDIENTE."
                            : "Se registró la solicitud #" + id + " en estado PENDIENTE.\nDías hábiles: " + diasTexto;
                    Alertas.info("Solicitud Registrada", mensaje);
                    onLimpiarSolicitud(null);
                    cargarSolicitudes();
                    renderizarMes();
                },
                error -> {
                    if (error instanceof IllegalArgumentException) {
                        Alertas.error("Validación", error.getMessage());
                    } else {
                        Errores.mostrar("Error de Base de Datos", "Registrar solicitud de ausencia", error);
                    }
                }
        );
    }

    @FXML
    private void onAprobarSolicitud(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        SolicitudAusenciaItem sel = tblSolicitudes.getSelectionModel().getSelectedItem();
        if (sel == null) {
            Alertas.error("Aviso", "Seleccione una solicitud.");
            return;
        }
        if (!"PENDIENTE".equals(sel.getEstado())) {
            Alertas.error("Aviso", "Solo se pueden aprobar solicitudes PENDIENTES.");
            return;
        }

        boolean ok = Alertas.confirmar("Aprobar Solicitud",
                "¿Aprobar la solicitud #" + sel.getIdSolicitud() + " de " + sel.getNombrePersona() + "?");
        if (!ok) return;

        int idSolicitud = sel.getIdSolicitud();
        String obs = txtObservacionesSol.getText();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Aprobar solicitud de ausencia",
                () -> {
                    calService.aprobarSolicitud(sesionActual, idSolicitud, obs);
                    return null;
                },
                ignored -> {
                    Alertas.info("Aprobada", "Solicitud #" + idSolicitud + " APROBADA.");
                    txtObservacionesSol.clear();
                    cargarSolicitudes();
                    renderizarMes();
                },
                error -> Errores.mostrar("Error", "Aprobar solicitud", error)
        );
    }

    @FXML
    private void onRechazarSolicitud(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        SolicitudAusenciaItem sel = tblSolicitudes.getSelectionModel().getSelectedItem();
        if (sel == null) {
            Alertas.error("Aviso", "Seleccione una solicitud.");
            return;
        }
        String obs = txtObservacionesSol.getText();
        if (obs == null || obs.isBlank()) {
            Alertas.error("Obligatorio", "Debe indicar el motivo del rechazo.");
            return;
        }

        boolean ok = Alertas.confirmar("Rechazar Solicitud",
                "¿Rechazar la solicitud #" + sel.getIdSolicitud() + "?");
        if (!ok) return;

        int idSolicitud = sel.getIdSolicitud();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Rechazar solicitud de ausencia",
                () -> {
                    calService.rechazarSolicitud(sesionActual, idSolicitud, obs);
                    return null;
                },
                ignored -> {
                    Alertas.info("Rechazada", "Solicitud #" + idSolicitud + " RECHAZADA.");
                    txtObservacionesSol.clear();
                    cargarSolicitudes();
                },
                error -> Errores.mostrar("Error", "Rechazar solicitud", error)
        );
    }

    @FXML
    private void onCancelarSolicitud(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        SolicitudAusenciaItem sel = tblSolicitudes.getSelectionModel().getSelectedItem();
        if (sel == null) {
            Alertas.error("Aviso", "Seleccione una solicitud.");
            return;
        }

        boolean ok = Alertas.confirmar("Cancelar Solicitud",
                "¿Cancelar la solicitud #" + sel.getIdSolicitud() + "?");
        if (!ok) return;

        int idSolicitud = sel.getIdSolicitud();
        String obs = txtObservacionesSol.getText();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Cancelar solicitud de ausencia",
                () -> {
                    calService.cancelarSolicitud(sesionActual, idSolicitud, obs);
                    return null;
                },
                ignored -> {
                    Alertas.info("Cancelada", "Solicitud #" + idSolicitud + " CANCELADA.");
                    txtObservacionesSol.clear();
                    cargarSolicitudes();
                },
                error -> Errores.mostrar("Error", "Cancelar solicitud", error)
        );
    }

    @FXML
    private void onLimpiarSolicitud(ActionEvent event) {
        if (sesionActual.getRole() == Role.OPERATOR) {
            seleccionarPersonaPropia();
        } else {
            cmbPersona.setValue(null);
        }
        cmbTipoSolicitud.setValue("VACACIONES");
        dtInicioAusencia.setValue(null);
        dtFinAusencia.setValue(null);
        txtMotivoAusencia.clear();
        txtDocumentoRef.clear();
        lblDiasHabiles.setText("—");
    }

    @FXML
    private void onRefrescarSolicitudes(ActionEvent event) {
        cargarSolicitudes();
    }

    @FXML
    private void onExportarAusencias(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_EXPORTACION_BLOQUEADA);
            return;
        }
        ObservableList<SolicitudAusenciaItem> items = tblSolicitudes.getItems();
        if (items == null || items.isEmpty()) {
            Alertas.error("Sin datos", "No hay solicitudes visibles en la tabla para exportar.");
            return;
        }

        String estadoFiltro = cmbFiltroEstadoSol.getValue();
        String personaFiltro = cmbFiltroPersonaSol.getValue();
        StringBuilder criterio = new StringBuilder();
        if (estadoFiltro != null && !"TODOS".equals(estadoFiltro)) {
            criterio.append("ESTADO: ").append(estadoFiltro);
        }
        if (personaFiltro != null && !"TODOS".equals(personaFiltro)) {
            if (criterio.length() > 0) criterio.append(" · ");
            criterio.append("PERSONAL: ").append(personaFiltro);
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Guardar Control de Ausencias y Vacaciones en Excel");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Libro de Excel (*.xlsx)", "*.xlsx"));
        fileChooser.setInitialFileName("CONTROL DE AUSENCIAS Y VACACIONES - " + LocalDate.now() + ".xlsx");

        Stage stage = (Stage) tblSolicitudes.getScene().getWindow();
        File archivo = fileChooser.showSaveDialog(stage);
        if (archivo == null) return;

        List<SolicitudAusenciaItem> snapshot = List.copyOf(items);
        String criterioFinal = criterio.toString();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Exportar ausencias a Excel",
                () -> {
                    excelExportService.exportarAusencias(snapshot, criterioFinal, archivo);
                    return snapshot.size();
                },
                cantidad -> Alertas.info("Exportación Exitosa",
                        "Se exportaron " + cantidad + " solicitud(es) a:\n" + archivo.getAbsolutePath()),
                error -> Errores.mostrar("Error al exportar", "Exportar ausencias a Excel", error)
        );
    }

    private void configurarTablasEventos() {
        colEvtId.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.numero(c.getValue().getIdEvento(), sesionActual)));
        colEvtTitulo.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getTitulo(), sesionActual)));
        colEvtTipo.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getTipoEventoTexto(), sesionActual)));
        colEvtInicio.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getFechaInicio() != null
                        ? c.getValue().getFechaInicio().format(FMT_FECHA) : null, sesionActual)));
        colEvtFin.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getFechaFin() != null
                        ? c.getValue().getFechaFin().format(FMT_FECHA) : null, sesionActual)));
        colEvtAplica.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getAplicaA(), sesionActual)));
        colEvtCreador.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getNombreCreador(), sesionActual)));

        tblEventos.setItems(eventosList);

        tblEventos.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                EventoCalendarioItem sel = tblEventos.getSelectionModel().getSelectedItem();
                if (sel != null) {
                    cargarEventoParaEdicion(sel);
                }
            }
        });
    }

    private void cargarEventoParaEdicion(EventoCalendarioItem evt) {
        eventoEditandoId = evt.getIdEvento();
        txtTituloEvento.setText(evt.getTitulo());
        txtDescEvento.setText(evt.getDescripcion());
        dtInicioEvento.setValue(evt.getFechaInicio());
        dtFinEvento.setValue(evt.getFechaFin());
        cmbTipoEvento.setValue(evt.getTipoEvento());
        txtAplicaA.setText(evt.getAplicaA());
        btnGuardarEvento.setText("💾 Actualizar Evento");
    }

    @FXML
    private void onGuardarEvento(ActionEvent event) {
        String titulo = txtTituloEvento.getText();
        String tipo = cmbTipoEvento.getValue();
        LocalDate inicio = dtInicioEvento.getValue();
        LocalDate fin = dtFinEvento.getValue();
        String desc = txtDescEvento.getText();
        String aplica = txtAplicaA.getText();

        if (titulo == null || titulo.isBlank()) {
            Alertas.error("Validación", "El título del evento es obligatorio.");
            return;
        }
        if (inicio == null || fin == null) {
            Alertas.error("Validación", "Las fechas de inicio y fin son obligatorias.");
            return;
        }

        Integer idEdicion = eventoEditandoId;
        Tareas.ejecutarExclusivo(
                rootPane,
                "Guardar evento de calendario",
                () -> {
                    if (idEdicion != null) {
                        calService.actualizarEvento(sesionActual, idEdicion, titulo, desc, inicio, fin, tipo, aplica, true);
                        return esEnmascarado()
                                ? "El evento fue actualizado."
                                : "El evento #" + idEdicion + " fue actualizado.";
                    } else {
                        int id = calService.crearEvento(sesionActual, titulo, desc, inicio, fin, tipo, aplica);
                        return esEnmascarado()
                                ? "Se creó el evento exitosamente."
                                : "Se creó el evento #" + id + " exitosamente.";
                    }
                },
                msg -> {
                    Alertas.info(idEdicion != null ? "Evento Actualizado" : "Evento Creado", msg);
                    onLimpiarEvento(null);
                    renderizarMes();
                },
                error -> {
                    if (error instanceof IllegalArgumentException) {
                        Alertas.error("Validación", error.getMessage());
                    } else {
                        Errores.mostrar("Error de Base de Datos", "Guardar evento de calendario", error);
                    }
                }
        );
    }

    @FXML
    private void onEliminarEvento(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_DATOS_OCULTOS);
            return;
        }
        EventoCalendarioItem sel = tblEventos.getSelectionModel().getSelectedItem();
        if (sel == null) {
            Alertas.error("Aviso", "Seleccione un evento para eliminar.");
            return;
        }

        boolean ok = Alertas.confirmar("Eliminar Evento",
                "¿Desactivar el evento \"" + sel.getTitulo() + "\"?\n(Se elimina lógicamente, no físicamente)");
        if (!ok) return;

        int idEvento = sel.getIdEvento();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Eliminar evento de calendario",
                () -> {
                    calService.eliminarEvento(sesionActual, idEvento);
                    return null;
                },
                ignored -> {
                    Alertas.info("Evento Eliminado", "El evento fue desactivado.");
                    renderizarMes();
                },
                error -> Errores.mostrar("Error", "Eliminar evento", error)
        );
    }

    @FXML
    private void onLimpiarEvento(ActionEvent event) {
        eventoEditandoId = null;
        txtTituloEvento.clear();
        txtDescEvento.clear();
        dtInicioEvento.setValue(null);
        dtFinEvento.setValue(null);
        cmbTipoEvento.setValue("FERIADO_NACIONAL");
        txtAplicaA.setText("TODOS");
        btnGuardarEvento.setText("💾 Guardar Evento");
    }

    @FXML
    private void onRefrescarEventos(ActionEvent event) {
        renderizarMes();
    }

    @FXML
    private void onCargarFeriados(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", "La carga de feriados predeterminados no está disponible en el modo de prueba.");
            return;
        }
        int anio = mesActual.getYear();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Cargar feriados y asuetos predeterminados",
                () -> calService.sembrarPredeterminados(sesionActual, anio, true),
                creados -> {
                    aniosVerificados.add(anio);
                    Alertas.info("Calendario Actualizado",
                            creados > 0
                                    ? "Se agregaron " + creados + " feriados/asuetos para " + anio + "."
                                    : "No había feriados/asuetos pendientes para " + anio + ".");
                    renderizarMes();
                },
                error -> Errores.mostrar("Error", "Cargar feriados y asuetos", error)
        );
    }

    @FXML
    private void onVolver(ActionEvent event) {
        Stage stage = (Stage) lblUsuarioHeader.getScene().getWindow();
        SceneManager.switchScene(stage, "principal.fxml", "Sistema de Inventario — Recursos Humanos");
    }

    private void seleccionarPersonaPropia() {
        if (sesionActual == null || sesionActual.getPersonId() == null) {
            return;
        }
        String prefijo = sesionActual.getPersonId() + " ";
        for (String opcion : cmbPersona.getItems()) {
            if (opcion.startsWith(prefijo)) {
                cmbPersona.setValue(opcion);
                return;
            }
        }
    }

    private Integer obtenerIdPersonaDeCombo(ComboBox<String> combo) {
        String val = combo.getValue();
        if (val == null || val.isBlank()) return null;
        try {
            return Integer.parseInt(val.split(" — ")[0].strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer obtenerIdPersonaDeFiltro(ComboBox<String> combo) {
        String val = combo.getValue();
        if (val == null || "TODOS".equals(val) || val.isBlank()) return null;
        return obtenerIdPersonaDeCombo(combo);
    }
}
