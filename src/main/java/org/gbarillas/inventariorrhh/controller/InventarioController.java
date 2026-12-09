package org.gbarillas.inventariorrhh.controller;

import java.io.File;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.ConstanciaCarnetItem;
import org.gbarillas.inventariorrhh.model.InventarioMensualItem;
import org.gbarillas.inventariorrhh.model.MaterialItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.security.Sesion;
import org.gbarillas.inventariorrhh.service.ExcelExportService;
import org.gbarillas.inventariorrhh.service.InventarioService;
import org.gbarillas.inventariorrhh.service.InventarioService.ValidationException;
import org.gbarillas.inventariorrhh.util.Alertas;
import org.gbarillas.inventariorrhh.util.DatosPrueba;
import org.gbarillas.inventariorrhh.util.Errores;
import org.gbarillas.inventariorrhh.util.Moneda;
import org.gbarillas.inventariorrhh.util.SceneManager;
import org.gbarillas.inventariorrhh.util.Tareas;

/**
 * Controller de la pantalla de Control de Inventario y Kardex.
 */
public class InventarioController {

    private static final Locale ES_GT = Locale.of("es", "GT");

    @FXML private BorderPane rootPane;
    @FXML private Label lblUsuarioHeader;

    @FXML private ComboBox<String> cmbMesInventario;
    @FXML private Spinner<Integer> spnAnioInventario;
    @FXML private Label lblPeriodoInventario;
    @FXML private TableView<InventarioMensualItem> tableInventario;
    @FXML private TableColumn<InventarioMensualItem, String> colInvNum;
    @FXML private TableColumn<InventarioMensualItem, String> colInvCodigo;
    @FXML private TableColumn<InventarioMensualItem, String> colInvMaterial;
    @FXML private TableColumn<InventarioMensualItem, String> colInvInicial;
    @FXML private TableColumn<InventarioMensualItem, String> colInvEntradas;
    @FXML private TableColumn<InventarioMensualItem, String> colInvSalidas;
    @FXML private TableColumn<InventarioMensualItem, String> colInvFinal;
    @FXML private Label lblTotalArticulos;
    @FXML private Label lblTotalEntradas;
    @FXML private Label lblTotalSalidas;
    @FXML private Label lblTotalStockFinal;

    @FXML private VBox boxAltaMaterial;
    @FXML private Label lblPermisoAlta;
    @FXML private TextField txtNuevoCodigo;
    @FXML private TextField txtNuevoNombre;
    @FXML private CheckBox chkNuevoEsCarnet;
    @FXML private TextField txtNuevoCantidad;
    @FXML private TextField txtNuevoPrecio;
    @FXML private TextField txtNuevoMotivo;
    @FXML private Button btnGuardarMaterial;

    @FXML private TableView<MaterialItem> tableCatalogo;
    @FXML private TableColumn<MaterialItem, String> colCatCodigo;
    @FXML private TableColumn<MaterialItem, String> colCatNombre;
    @FXML private TableColumn<MaterialItem, String> colCatStock;
    @FXML private TableColumn<MaterialItem, String> colCatTipo;
    @FXML private TableColumn<MaterialItem, String> colCatPrecio;
    @FXML private TableColumn<MaterialItem, String> colCatEstado;

    @FXML private VBox boxAjusteStock;
    @FXML private Label lblMaterialSeleccionado;
    @FXML private ComboBox<String> cmbTipoAjuste;
    @FXML private TextField txtCantidadAjuste;
    @FXML private TextField txtMotivoAjuste;
    @FXML private Button btnAplicarAjuste;
    @FXML private Button btnCambiarEstadoMaterial;
    @FXML private Button btnEliminarMaterial;

    @FXML private ComboBox<MaterialItem> cmbMaterialMerma;
    @FXML private TextField txtCantidadMerma;
    @FXML private Label lblCodigoCarnetMerma;
    @FXML private TextField txtCodigoCarnetMerma;
    @FXML private TextField txtMotivoMerma;

    @FXML private ComboBox<String> cmbMesConstancia;
    @FXML private Spinner<Integer> spnAnioConstancia;
    @FXML private ComboBox<String> cmbRenglonConstancia;
    @FXML private Label lblTotalConstancia;
    @FXML private TableView<ConstanciaCarnetItem> tableConstancia;
    @FXML private TableColumn<ConstanciaCarnetItem, String> colConstNum;
    @FXML private TableColumn<ConstanciaCarnetItem, String> colConstId;
    @FXML private TableColumn<ConstanciaCarnetItem, String> colConstApellidos;
    @FXML private TableColumn<ConstanciaCarnetItem, String> colConstNombres;
    @FXML private TableColumn<ConstanciaCarnetItem, String> colConstTarjeta;

    private InventarioService inventarioService;
    private ExcelExportService excelExportService;
    private UserSession currentSession;

    private static final String[] MESES = {
            "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
            "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    };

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
            this.inventarioService = new InventarioService(db);
            this.excelExportService = new ExcelExportService();
        } catch (RuntimeException ex) {
            Errores.mostrar("Error de configuración", "Inicializar Inventario", ex);
            return;
        }

        configurarSpinnersYCombos();
        configurarTablas();
        aplicarRestriccionesRol();

        onMesActualInventario(null);
        cargarCatalogoYMerma();
    }

    private void configurarSpinnersYCombos() {
        LocalDate hoy = LocalDate.now();

        ObservableList<String> listaMeses = FXCollections.observableArrayList(MESES);
        cmbMesInventario.setItems(listaMeses);
        cmbMesInventario.getSelectionModel().select(hoy.getMonthValue() - 1);

        cmbMesConstancia.setItems(FXCollections.observableArrayList(MESES));
        cmbMesConstancia.getSelectionModel().select(hoy.getMonthValue() - 1);

        spnAnioInventario.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(2020, 2035, hoy.getYear()));
        spnAnioConstancia.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(2020, 2035, hoy.getYear()));

        cmbRenglonConstancia.setItems(FXCollections.observableArrayList("011", "022", "029", "031"));
        cmbRenglonConstancia.getSelectionModel().select("011");

        cmbTipoAjuste.setItems(FXCollections.observableArrayList(
                "➕ Entrada / Reabastecimiento (+)",
                "➖ Reducción / Ajuste (-)"
        ));
        cmbTipoAjuste.setValue("➕ Entrada / Reabastecimiento (+)");

        cmbMaterialMerma.valueProperty().addListener((obs, oldVal, material) -> {
            boolean esCarnet = (material != null && material.isEsCarnet());
            lblCodigoCarnetMerma.setVisible(esCarnet);
            lblCodigoCarnetMerma.setManaged(esCarnet);
            txtCodigoCarnetMerma.setVisible(esCarnet);
            txtCodigoCarnetMerma.setManaged(esCarnet);

            if (esCarnet) {
                txtCantidadMerma.setText("1");
                txtCantidadMerma.setDisable(true);
            } else {
                txtCantidadMerma.setDisable(false);
            }
        });
    }

    private void configurarTablas() {
        colInvNum.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.numero(c.getValue().getNumero(), currentSession)));
        colInvCodigo.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getCodigo(), currentSession)));
        colInvMaterial.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getMaterial(), currentSession)));
        colInvInicial.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.numero(c.getValue().getSaldoInicial(), currentSession)));
        colInvEntradas.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.numero(c.getValue().getEntradas(), currentSession)));
        colInvSalidas.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.numero(c.getValue().getSalidas(), currentSession)));
        colInvFinal.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.numero(c.getValue().getSaldoFinal(), currentSession)));
        tableInventario.setPlaceholder(new Label("No hay movimientos registrados para el mes seleccionado."));

        colCatCodigo.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getIdMaterial(), currentSession)));
        colCatNombre.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getNombreMaterial(), currentSession)));
        colCatStock.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.numero(c.getValue().getStock(), currentSession)));
        colCatTipo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().isEsCarnet() ? "🪪 Carné" : "📦 Consumible"));
        colCatPrecio.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.moneda(c.getValue().getPrecioMaterial(), currentSession)));
        colCatEstado.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().isActivo() ? "Activo" : "Inactivo"));
        tableCatalogo.setPlaceholder(new Label("No hay materiales en el catálogo."));

        btnAplicarAjuste.setDisable(true);
        btnCambiarEstadoMaterial.setDisable(true);
        btnEliminarMaterial.setDisable(true);

        tableCatalogo.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, item) -> {
            boolean puedeEditar = (currentSession.getRole() == Role.MANAGER || currentSession.getRole() == Role.DEVELOPER);
            if (item != null) {
                lblMaterialSeleccionado.setText(String.format("Seleccionado: %s — %s (Stock actual: %s)",
                        DatosPrueba.texto(item.getIdMaterial(), currentSession),
                        DatosPrueba.texto(item.getNombreMaterial(), currentSession),
                        DatosPrueba.numero(item.getStock(), currentSession)));
                btnAplicarAjuste.setDisable(!puedeEditar || !item.isActivo());
                btnCambiarEstadoMaterial.setDisable(!puedeEditar);
                btnEliminarMaterial.setDisable(!puedeEditar);

                if (item.isActivo()) {
                    btnCambiarEstadoMaterial.setText("🚫 Desactivar");
                    btnCambiarEstadoMaterial.setStyle("-fx-background-color: #c62828; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
                } else {
                    btnCambiarEstadoMaterial.setText("✔ Reactivar");
                    btnCambiarEstadoMaterial.setStyle("-fx-background-color: #2e7d32; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
                }
            } else {
                lblMaterialSeleccionado.setText("Seleccione un material de la tabla para operar");
                btnAplicarAjuste.setDisable(true);
                btnCambiarEstadoMaterial.setDisable(true);
                btnEliminarMaterial.setDisable(true);
            }
        });

        colConstNum.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.numero(c.getValue().getNumero(), currentSession)));
        colConstId.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getEmpleadoId(), currentSession)));
        colConstApellidos.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getApellido1() + (c.getValue().getApellido2() != null
                        ? " " + c.getValue().getApellido2() : ""), currentSession)));
        colConstNombres.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getNombres(), currentSession)));
        colConstTarjeta.setCellValueFactory(c -> new SimpleStringProperty(
                DatosPrueba.texto(c.getValue().getTarjeta(), currentSession)));
        tableConstancia.setPlaceholder(new Label("Seleccione mes, año y renglón, luego pulse 'Generar Constancia'."));
    }

    private void aplicarRestriccionesRol() {
        boolean puedeCrearMaterial = (currentSession.getRole() == Role.MANAGER || currentSession.getRole() == Role.DEVELOPER);
        if (!puedeCrearMaterial) {
            boxAltaMaterial.setDisable(true);
            boxAjusteStock.setDisable(true);
            lblPermisoAlta.setText("⚠ Función deshabilitada para su rol (requiere ENCARGADO o DESARROLLADOR)");
            lblPermisoAlta.getStyleClass().removeAll("text-muted", "state-danger");
            lblPermisoAlta.getStyleClass().addAll("state-danger", "text-bold");
        }
    }

    private boolean puedeEliminarMateriales() {
        return currentSession != null
                && (currentSession.getRole() == Role.MANAGER || currentSession.getRole() == Role.DEVELOPER);
    }

    private boolean esEnmascarado() {
        return currentSession != null && currentSession.isMasked();
    }

    @FXML
    private void onConsultarInventarioMensual(ActionEvent event) {
        int mesIdx = cmbMesInventario.getSelectionModel().getSelectedIndex();
        if (mesIdx < 0) mesIdx = 0;
        int mes = mesIdx + 1;
        int anio = spnAnioInventario.getValue();

        LocalDate fechaCorte = LocalDate.of(anio, mes, 1);
        lblPeriodoInventario.setText("Periodo: " + MESES[mesIdx] + " " + anio);

        if (esEnmascarado()) {
            tableInventario.setItems(FXCollections.observableArrayList());
            tableInventario.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            lblTotalArticulos.setText("Artículos: " + DatosPrueba.MASCARA);
            lblTotalEntradas.setText("Total Entradas: " + DatosPrueba.MASCARA);
            lblTotalSalidas.setText("Total Salidas: " + DatosPrueba.MASCARA);
            lblTotalStockFinal.setText("Stock Final en Bodega: " + DatosPrueba.MASCARA);
            return;
        }

        Tareas.ejecutarCompartido(
                rootPane,
                "Consultar inventario mensual",
                () -> inventarioService.listarInventarioMensual(fechaCorte, currentSession),
                items -> {
                    tableInventario.setItems(FXCollections.observableArrayList(items));

                    int totalEntradas = 0;
                    int totalSalidas = 0;
                    int totalStockFinal = 0;
                    for (InventarioMensualItem it : items) {
                        totalEntradas += it.getEntradas();
                        totalSalidas += it.getSalidas();
                        totalStockFinal += it.getSaldoFinal();
                    }

                    lblTotalArticulos.setText("Artículos: " + items.size());
                    lblTotalEntradas.setText("Total Entradas: " + totalEntradas);
                    lblTotalSalidas.setText("Total Salidas: " + totalSalidas);
                    lblTotalStockFinal.setText("Stock Final en Bodega: " + totalStockFinal);
                },
                error -> Errores.mostrar("Error al consultar inventario mensual", "Consultar inventario mensual", error)
        );
    }

    @FXML
    private void onMesActualInventario(ActionEvent event) {
        LocalDate hoy = LocalDate.now();
        cmbMesInventario.getSelectionModel().select(hoy.getMonthValue() - 1);
        spnAnioInventario.getValueFactory().setValue(hoy.getYear());
        onConsultarInventarioMensual(event);
    }

    private void cargarCatalogoYMerma() {
        if (esEnmascarado()) {
            tableCatalogo.setItems(FXCollections.observableArrayList());
            tableCatalogo.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            cmbMaterialMerma.setItems(FXCollections.observableArrayList());
            return;
        }
        Tareas.ejecutarCompartido(
                rootPane,
                "Cargar catálogo de materiales",
                () -> inventarioService.listarCatalogoCompleto(currentSession),
                catalogo -> {
                    tableCatalogo.setItems(FXCollections.observableArrayList(catalogo));
                    List<MaterialItem> activos = catalogo.stream()
                            .filter(MaterialItem::isActivo)
                            .toList();
                    cmbMaterialMerma.setItems(FXCollections.observableArrayList(activos));
                },
                error -> Errores.mostrar("Error al cargar catálogo de materiales", "Cargar catálogo completo", error)
        );
    }

    @FXML
    private void onRefrescarCatalogo(ActionEvent event) {
        cargarCatalogoYMerma();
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

    @FXML
    private void onGuardarNuevoMaterial(ActionEvent event) {
        String codigo = txtNuevoCodigo.getText();
        String nombre = txtNuevoNombre.getText();
        boolean esCarnet = chkNuevoEsCarnet.isSelected();
        String cantStr = txtNuevoCantidad.getText();
        String precioStr = txtNuevoPrecio.getText();
        String motivo = txtNuevoMotivo.getText();

        int cantidadInicial;
        try {
            cantidadInicial = Integer.parseInt(cantStr.strip());
            if (cantidadInicial < 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            Alertas.info("Cantidad inválida", "La cantidad inicial debe ser un número entero mayor o igual a 0.");
            return;
        }

        BigDecimal precio = null;
        if (precioStr != null && !precioStr.isBlank()) {
            try {
                precio = new BigDecimal(precioStr.strip().replace(",", "."));
                if (precio.compareTo(BigDecimal.ZERO) < 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                Alertas.info("Precio inválido", "El precio unitario debe ser un valor decimal mayor o igual a 0 (ej. 3.50).");
                return;
            }
        }

        boolean confirmar = Alertas.confirmar(
                "Confirmar Alta de Material",
                "¿Desea registrar el material '" + nombre + "' con código '" + codigo + "'?\n"
                        + "El saldo inicial (" + cantidadInicial + " unidades) entrará inmediatamente al kardex como AJUSTE."
        );
        if (!confirmar) return;

        BigDecimal precioFinal = precio;
        Tareas.ejecutarExclusivo(
                rootPane,
                "Registrar nuevo material",
                () -> {
                    inventarioService.crearMaterialInicial(
                            currentSession, codigo, nombre, cantidadInicial, esCarnet, precioFinal, motivo);
                    return null;
                },
                ignored -> {
                    Alertas.info("Material Registrado", "✔ El material fue dado de alta exitosamente en el inventario.");
                    txtNuevoCodigo.clear();
                    txtNuevoNombre.clear();
                    chkNuevoEsCarnet.setSelected(false);
                    txtNuevoCantidad.setText("0");
                    txtNuevoPrecio.clear();
                    txtNuevoMotivo.clear();
                    cargarCatalogoYMerma();
                    onConsultarInventarioMensual(null);
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.info("Validación requerida", ve.getMessage());
                    } else {
                        Errores.mostrar("Error al registrar material", "Alta de material inicial", error);
                    }
                }
        );
    }

    @FXML
    private void onAplicarAjusteStock(ActionEvent event) {
        MaterialItem seleccionado = tableCatalogo.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            Alertas.info("Material requerido", "Seleccione un material de la tabla para ajustar.");
            return;
        }

        int cantidad;
        try {
            cantidad = Integer.parseInt(txtCantidadAjuste.getText().strip());
            if (cantidad <= 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            Alertas.info("Cantidad inválida", "La cantidad debe ser un número entero mayor a 0.");
            return;
        }

        String operacion = cmbTipoAjuste.getValue();
        int ajusteFinal = (operacion != null && operacion.contains("Reducción")) ? -cantidad : cantidad;

        if (ajusteFinal < 0 && Math.abs(ajusteFinal) > seleccionado.getStock()) {
            Alertas.info("Stock insuficiente", "No puede reducir más unidades que el stock actual (" + seleccionado.getStock() + ").");
            return;
        }

        String motivo = txtMotivoAjuste.getText();
        if (motivo == null || motivo.isBlank()) {
            Alertas.info("Motivo requerido", "Debe ingresar una justificación o motivo para el movimiento de inventario.");
            txtMotivoAjuste.requestFocus();
            return;
        }

        String accionTexto = (ajusteFinal > 0) ? "ingresar " + cantidad + " unidad(es) al stock" : "descontar " + cantidad + " unidad(es) del stock";
        boolean ok = Alertas.confirmar(
                "Confirmar Ajuste de Stock",
                "¿Desea " + accionTexto + " de '" + seleccionado.getNombreMaterial() + "' (" + seleccionado.getIdMaterial() + ")?\n\n"
                        + "El movimiento se registrará en el Kardex como AJUSTE auditado."
        );
        if (!ok) return;

        String idMaterial = seleccionado.getIdMaterial();
        String nombreMaterial = seleccionado.getNombreMaterial();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Ajustar stock de material",
                () -> {
                    inventarioService.ajustarStockMaterial(currentSession, idMaterial, ajusteFinal, motivo);
                    return null;
                },
                ignored -> {
                    Alertas.info("Stock Actualizado", "✔ Se actualizó exitosamente el stock de '" + nombreMaterial + "'.");
                    txtCantidadAjuste.clear();
                    txtMotivoAjuste.clear();
                    cargarCatalogoYMerma();
                    onConsultarInventarioMensual(null);
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.info("Validación", ve.getMessage());
                    } else {
                        Errores.mostrar("Error en base de datos", "Ajustar stock de material", error);
                    }
                }
        );
    }

    @FXML
    private void onCambiarEstadoMaterial(ActionEvent event) {
        MaterialItem seleccionado = tableCatalogo.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            Alertas.info("Material requerido", "Seleccione un material de la tabla.");
            return;
        }

        boolean nuevoEstado = !seleccionado.isActivo();
        String accion = nuevoEstado ? "reactivar" : "desactivar (eliminar del catálogo activo)";

        boolean ok = Alertas.confirmar(
                "Confirmar cambio de estado",
                "¿Desea " + accion + " el material '" + seleccionado.getNombreMaterial() + "' (" + seleccionado.getIdMaterial() + ")?"
        );
        if (!ok) return;

        String idMaterial = seleccionado.getIdMaterial();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Cambiar estado de material",
                () -> {
                    inventarioService.cambiarEstadoMaterial(currentSession, idMaterial, nuevoEstado);
                    return null;
                },
                ignored -> {
                    Alertas.info("Catálogo Actualizado", "El material ha sido " + (nuevoEstado ? "reactivado" : "desactivado") + " exitosamente.");
                    cargarCatalogoYMerma();
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.info("Validación", ve.getMessage());
                    } else {
                        Errores.mostrar("Error en base de datos", "Cambiar estado de material", error);
                    }
                }
        );
    }

    @FXML
    private void onEliminarMaterial(ActionEvent event) {
        MaterialItem seleccionado = tableCatalogo.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            Alertas.info("Material requerido", "Seleccione un material de la tabla para eliminar.");
            return;
        }

        if (!puedeEliminarMateriales()) {
            Alertas.info("Acceso denegado", "Solo el ENCARGADO o DESARROLLADOR puede eliminar materiales.");
            return;
        }

        boolean ok = Alertas.confirmarSiNo(
                "Eliminar material",
                "¿Está seguro de eliminar '" + seleccionado.getNombreMaterial()
                        + "' (" + seleccionado.getIdMaterial() + ")?\n\n"
                        + "Se creará una solicitud de eliminación para ENCARGADO y DESARROLLADOR.\n"
                        + "El material y todo su historial (stock, kardex, visitas, compras, ingresos y mermas) "
                        + "se conservarán hasta que confirme 'Eliminar definitivamente el historial del material' "
                        + "desde la pantalla Notificaciones del menú Administración.\n\n"
                        + "Esta acción no se puede deshacer después de la confirmación definitiva."
        );
        if (!ok) {
            return;
        }

        String idMaterial = seleccionado.getIdMaterial();
        String nombreMaterial = seleccionado.getNombreMaterial();
        Tareas.ejecutarExclusivo(
                rootPane,
                "Solicitar eliminación de material",
                () -> {
                    inventarioService.eliminarMaterial(currentSession, idMaterial);
                    return null;
                },
                ignored -> {
                    Alertas.info("Solicitud de eliminación creada",
                            "✔ Se creó la solicitud para el material '" + nombreMaterial + "'.\n"
                                    + "El material y su historial se conservan hasta que confirme la eliminación "
                                    + "definitiva desde Notificaciones (menú Administración).");
                    tableCatalogo.getSelectionModel().clearSelection();
                    cargarCatalogoYMerma();
                    onConsultarInventarioMensual(null);
                },
                error -> mostrarErrorNegocio(
                        "No se puede solicitar la eliminación del material",
                        "Solicitar eliminación de material",
                        error)
        );
    }

    @FXML
    private void onRegistrarMerma(ActionEvent event) {
        MaterialItem material = cmbMaterialMerma.getValue();
        if (material == null) {
            Alertas.info("Material requerido", "Seleccione el material que sufrió la merma.");
            return;
        }

        int cantidad;
        try {
            cantidad = Integer.parseInt(txtCantidadMerma.getText().strip());
            if (cantidad <= 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            Alertas.info("Cantidad inválida", "La cantidad debe ser un número entero mayor a 0.");
            return;
        }

        if (cantidad > material.getStock()) {
            Alertas.info("Stock insuficiente",
                    "No se puede registrar una merma de " + cantidad + " unidad(es). El stock disponible es de " + material.getStock() + ".");
            return;
        }

        String codigoCarnet = txtCodigoCarnetMerma.getText();
        String motivo = txtMotivoMerma.getText();

        boolean confirmar = Alertas.confirmar(
                "Confirmar Registro de Merma",
                "¿Desea reportar la merma de " + cantidad + " unidad(es) de '" + material.getNombreMaterial() + "'?\n"
                        + "Esta acción descontará el stock físico y se asentará en el kardex como MERMA irreversible."
        );
        if (!confirmar) return;

        String idMaterial = material.getIdMaterial();
        boolean esCarnet = material.isEsCarnet();

        Tareas.ejecutarExclusivo(
                rootPane,
                "Registrar merma",
                () -> inventarioService.registrarMerma(
                        currentSession, idMaterial, cantidad, codigoCarnet, motivo, esCarnet),
                idMerma -> {
                    String mensaje = esEnmascarado()
                            ? "✔ Merma registrada exitosamente.\n"
                                    + "Se descontó del stock y quedó asentada en el kardex."
                            : "✔ Merma #" + idMerma + " registrada exitosamente.\n"
                                    + "Se descontó del stock y quedó asentada en el kardex.";
                    Alertas.info("Merma Registrada", mensaje);
                    onLimpiarFormMerma(null);
                    cargarCatalogoYMerma();
                    onConsultarInventarioMensual(null);
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.info("Validación requerida", ve.getMessage());
                    } else {
                        Errores.mostrar("Error al registrar merma", "Registrar merma en MySQL", error);
                    }
                }
        );
    }

    @FXML
    private void onLimpiarFormMerma(ActionEvent event) {
        cmbMaterialMerma.setValue(null);
        txtCantidadMerma.setText("1");
        txtCodigoCarnetMerma.clear();
        txtMotivoMerma.clear();
    }

    @FXML
    private void onConsultarConstanciaCarnets(ActionEvent event) {
        int mesIdx = cmbMesConstancia.getSelectionModel().getSelectedIndex();
        if (mesIdx < 0) mesIdx = 0;
        int mes = mesIdx + 1;
        int anio = spnAnioConstancia.getValue();
        String renglon = cmbRenglonConstancia.getValue();
        LocalDate fechaCorte = LocalDate.of(anio, mes, 1);

        if (esEnmascarado()) {
            tableConstancia.setItems(FXCollections.observableArrayList());
            tableConstancia.setPlaceholder(new Label(DatosPrueba.TEXTO_DATOS_OCULTOS));
            lblTotalConstancia.setText("Total tarjetas emitidas en Renglón " + renglon + ": " + DatosPrueba.MASCARA);
            return;
        }

        Tareas.ejecutarExclusivo(
                rootPane,
                "Consultar constancia de carnets",
                () -> inventarioService.listarConstanciaCarnets(fechaCorte, renglon, currentSession),
                items -> {
                    tableConstancia.setItems(FXCollections.observableArrayList(items));
                    lblTotalConstancia.setText("Total tarjetas emitidas en Renglón " + renglon + ": " + items.size());
                },
                error -> {
                    if (error instanceof ValidationException ve) {
                        Alertas.info("Validación requerida", ve.getMessage());
                    } else {
                        Errores.mostrar("Error al consultar constancia de carnets", "Consultar constancia de carnets", error);
                    }
                }
        );
    }

    @FXML
    private void onExportarExcelInventario(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_EXPORTACION_BLOQUEADA);
            return;
        }
        ObservableList<InventarioMensualItem> items = tableInventario.getItems();
        if (items == null || items.isEmpty()) {
            Alertas.error("Sin datos", "No hay datos de inventario en la tabla para exportar.");
            return;
        }

        int mesIdx = cmbMesInventario.getSelectionModel().getSelectedIndex();
        if (mesIdx < 0) mesIdx = 0;
        int anio = spnAnioInventario.getValue();
        String mesMayus = MESES[mesIdx].toUpperCase(ES_GT);

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Guardar Informe Inventario RRHH en Excel");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Libro de Excel (*.xlsx)", "*.xlsx"));
        fileChooser.setInitialFileName("INFORME INVENTARIO RRHH - " + mesMayus + " " + anio + " - " + LocalDate.now() + ".xlsx");

        Stage stage = (Stage) lblUsuarioHeader.getScene().getWindow();
        File archivo = fileChooser.showSaveDialog(stage);
        if (archivo == null) return;

        List<InventarioMensualItem> snapshot = List.copyOf(items);
        Tareas.ejecutarExclusivo(
                rootPane,
                "Exportar inventario mensual a Excel",
                () -> excelExportService.exportarInventarioMensual(snapshot, mesMayus, anio, archivo),
                () -> Alertas.info("Exportación Exitosa",
                        "Se exportó el Informe de Inventario a:\n" + archivo.getAbsolutePath()),
                error -> Errores.mostrar("Error al exportar", "Exportar inventario mensual", error)
        );
    }

    @FXML
    private void onExportarExcelConstancia(ActionEvent event) {
        if (esEnmascarado()) {
            Alertas.info("Modo de prueba", DatosPrueba.TEXTO_EXPORTACION_BLOQUEADA);
            return;
        }
        ObservableList<ConstanciaCarnetItem> items = tableConstancia.getItems();
        if (items == null || items.isEmpty()) {
            Alertas.error("Sin datos", "No hay constancias de carnets en la tabla para exportar.");
            return;
        }

        int mesIdx = cmbMesConstancia.getSelectionModel().getSelectedIndex();
        if (mesIdx < 0) mesIdx = 0;
        int anio = spnAnioConstancia.getValue();
        String renglon = cmbRenglonConstancia.getValue();
        String mesMayus = MESES[mesIdx].toUpperCase(ES_GT);

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Guardar Constancia de Carnets en Excel");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Libro de Excel (*.xlsx)", "*.xlsx"));
        fileChooser.setInitialFileName("INFORME CONSTANCIA DE ENTREGA DE CARNÉ - " + mesMayus + " " + anio
                + " - RENGLÓN " + renglon + " - " + LocalDate.now() + ".xlsx");

        Stage stage = (Stage) lblUsuarioHeader.getScene().getWindow();
        File archivo = fileChooser.showSaveDialog(stage);
        if (archivo == null) return;

        List<ConstanciaCarnetItem> snapshot = List.copyOf(items);
        Tareas.ejecutarExclusivo(
                rootPane,
                "Exportar constancia de carnets a Excel",
                () -> excelExportService.exportarConstanciaCarnets(snapshot, mesMayus, anio, renglon, archivo),
                () -> Alertas.info("Exportación Exitosa",
                        "Se exportó la constancia de carnets a:\n" + archivo.getAbsolutePath()),
                error -> Errores.mostrar("Error al exportar", "Exportar constancia de carnets", error)
        );
    }

    @FXML
    private void onVolver(ActionEvent event) {
        Stage stage = (Stage) lblUsuarioHeader.getScene().getWindow();
        SceneManager.switchScene(stage, "principal.fxml", "Inventario RR.HH. — Congreso de la República");
    }
}
