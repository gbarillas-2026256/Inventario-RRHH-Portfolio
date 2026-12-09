package org.gbarillas.inventariorrhh.service;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.ClientAnchor;
import org.apache.poi.ss.usermodel.Drawing;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.PrintSetup;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.RegionUtil;
import org.apache.poi.util.Units;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.gbarillas.inventariorrhh.model.BienItem;
import org.gbarillas.inventariorrhh.model.ConstanciaCarnetItem;
import org.gbarillas.inventariorrhh.model.HistorialEstadoItem;
import org.gbarillas.inventariorrhh.model.InventarioMensualItem;
import org.gbarillas.inventariorrhh.model.ReporteDetalladoItem;
import org.gbarillas.inventariorrhh.model.SolicitudAusenciaItem;
import org.gbarillas.inventariorrhh.model.VisitaResumen;

/**
 * Servicio utilitario para la exportación de información a formato Excel (.xlsx).
 *
 * Basado en la plantilla institucional oficial ("ENVIO OCTUBRE RENGLON 011" y
 * "REPORTE DE VISITAS Y ENTREGAS"):
 * - Logo institucional del Congreso de la República en la parte superior (filas 0..7).
 * - Encabezado oficial de 4 líneas centrado en negrita (filas 8..11).
 * - Relleno celeste institucional (#33CCFF) en encabezados de tabla y etiquetas de totales.
 * - Bordes negros nítidos (sin bordes grises) y fondo blanco en datos y cifras totales.
 * - Códigos e IDs protegidos como texto (@) para preservar ceros a la izquierda.
 * - Repetición automática de logo, membrete y cabeceras al imprimir.
 */
public class ExcelExportService {

    private static final DateTimeFormatter FMT_FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String LOGO_MEMBRETE_PATH = "/org/gbarillas/inventariorrhh/images/membrete_congreso.png";
    private static final int FILAS_LOGO = 8; // Filas 0..7 reservadas para la imagen institucional
    private static final byte[] RGB_CELESTE_ENCABEZADO = new byte[]{(byte) 0x33, (byte) 0xCC, (byte) 0xFF};

    // ══════════════════════════════════════════════════════════════
    //  1. CONSTANCIA MENSUAL DE ENTREGA DE CARNÉ POR RENGLÓN
    // ══════════════════════════════════════════════════════════════

    /**
     * Exporta la constancia mensual de carnets entregados bajo un renglón específico,
     * replicando exactamente el diseño del archivo "ENVIO OCTUBRE RENGLON 011".
     */
    public void exportarConstanciaCarnets(List<ConstanciaCarnetItem> items, String mesMayusculas,
                                          int anio, String renglon, File destino) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("RENGLON " + textoSeguro(renglon));
            sheet.setDisplayGridlines(true);

            EstilosComunes est = new EstilosComunes(workbook);
            String fechaEnvio = LocalDate.now().format(FMT_FECHA);
            int numCols = 6;

            prepararEspacioLogo(sheet);
            crearEncabezadoCuatroLineas(
                    sheet, est, numCols,
                    "UNIDAD DE ACTUALIZACIÓN DE DATOS",
                    "CONSTANCIA DE ENTREGA DE CARNÉ BAJO RENGLÓN " + textoSeguro(renglon),
                    textoSeguro(mesMayusculas).toUpperCase() + " DE " + anio,
                    "FECHA DE ENVIO A LA UNIDAD DE ARCHIVO " + fechaEnvio
            );

            sheet.createRow(FILAS_LOGO + 4); // Fila 12 vacía separadora

            String[] headers = {"No.", "ID", "APELLIDO 1", "APELLIDO 2", "NOMBRES", "TARJETA"};
            int headerRowIdx = FILAS_LOGO + 5; // Fila 13
            crearFilaEncabezadoTabla(sheet, headerRowIdx, headers, est.header);

            int rowIdx = headerRowIdx + 1; // Fila 14
            int total = (items != null) ? items.size() : 0;
            if (items != null) {
                for (ConstanciaCarnetItem item : items) {
                    Row row = sheet.createRow(rowIdx++);
                    row.setHeightInPoints(15.5f);

                    Cell cNo = row.createCell(0);
                    cNo.setCellValue(item.getNumero());
                    cNo.setCellStyle(est.centro);

                    Cell cId = row.createCell(1);
                    cId.setCellValue(textoSeguro(item.getEmpleadoId()));
                    cId.setCellStyle(est.textoCentro);

                    Cell cApe1 = row.createCell(2);
                    cApe1.setCellValue(textoSeguro(item.getApellido1()));
                    cApe1.setCellStyle(est.textoCentrado);

                    Cell cApe2 = row.createCell(3);
                    cApe2.setCellValue(textoSeguro(item.getApellido2()));
                    cApe2.setCellStyle(est.textoCentrado);

                    Cell cNombres = row.createCell(4);
                    cNombres.setCellValue(textoSeguro(item.getNombres()));
                    cNombres.setCellStyle(est.textoCentrado);

                    Cell cTarjeta = row.createCell(5);
                    cTarjeta.setCellValue(textoSeguro(item.getTarjeta()));
                    cTarjeta.setCellStyle(est.textoCentro);
                }
            }

            // Fila vacía con cuadrícula antes del total (como en ENVIO OCTUBRE RENGLON 011)
            crearFilaSeparadoraConBordes(sheet, rowIdx++, numCols, est);

            // Fila final de cierre con borde MEDIUM negro
            crearFilaTotal(sheet, rowIdx,
                    "TOTAL DE CONSTANCIAS  REMITIDAS A LA UNIDAD DE ARCHIVO",
                    total, 0, 4, 5, est);

            ajustarColumnasEImpresion(sheet, headerRowIdx, headers.length, false, est);
            insertarLogoCongreso(workbook, sheet, numCols);
            escribirArchivo(workbook, destino);
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  2. INFORME MENSUAL DE INVENTARIO (KARDEX DE MATERIALES)
    // ══════════════════════════════════════════════════════════════

    /**
     * Exporta el inventario mensual (Kardex de materiales y consumibles) con logo,
     * encabezado oficial de 4 líneas y bordes negros nítidos.
     */
    public void exportarInventarioMensual(List<InventarioMensualItem> items, String mesMayusculas,
                                          int anio, File destino) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Inventario Mensual");
            sheet.setDisplayGridlines(true);

            EstilosComunes est = new EstilosComunes(workbook);
            String fechaEnvio = LocalDate.now().format(FMT_FECHA);
            int numCols = 7;

            prepararEspacioLogo(sheet);
            crearEncabezadoCuatroLineas(
                    sheet, est, numCols,
                    "UNIDAD DE ACTUALIZACIÓN DE DATOS",
                    "INFORME INVENTARIO RRHH",
                    textoSeguro(mesMayusculas).toUpperCase() + " DE " + anio,
                    "FECHA DE ENVIO A LA UNIDAD DE ARCHIVO " + fechaEnvio
            );

            sheet.createRow(FILAS_LOGO + 4);

            String[] headers = {"No.", "Código", "Material", "Saldo Inicial", "Entradas", "Salidas", "Saldo Final"};
            int headerRowIdx = FILAS_LOGO + 5;
            crearFilaEncabezadoTabla(sheet, headerRowIdx, headers, est.header);

            int rowIdx = headerRowIdx + 1;
            int totalArticulos = (items != null) ? items.size() : 0;
            if (items != null) {
                for (InventarioMensualItem item : items) {
                    Row row = sheet.createRow(rowIdx++);
                    row.setHeightInPoints(15.5f);

                    Cell cNo = row.createCell(0);
                    cNo.setCellValue(item.getNumero());
                    cNo.setCellStyle(est.centro);

                    Cell cCod = row.createCell(1);
                    cCod.setCellValue(textoSeguro(item.getCodigo()));
                    cCod.setCellStyle(est.textoCentro);

                    Cell cNom = row.createCell(2);
                    cNom.setCellValue(textoSeguro(item.getMaterial()));
                    cNom.setCellStyle(est.textoCentrado);

                    Cell cIni = row.createCell(3);
                    cIni.setCellValue(item.getSaldoInicial());
                    cIni.setCellStyle(est.numero);

                    Cell cEnt = row.createCell(4);
                    cEnt.setCellValue(item.getEntradas());
                    cEnt.setCellStyle(est.numero);

                    Cell cSal = row.createCell(5);
                    cSal.setCellValue(item.getSalidas());
                    cSal.setCellStyle(est.numero);

                    Cell cFin = row.createCell(6);
                    cFin.setCellValue(item.getSaldoFinal());
                    cFin.setCellStyle(est.numero);
                }
            }

            crearFilaSeparadoraConBordes(sheet, rowIdx++, numCols, est);
            crearFilaTotal(sheet, rowIdx, "TOTAL DE MATERIALES INCLUIDOS:", totalArticulos, 0, 5, 6, est);

            ajustarColumnasEImpresion(sheet, headerRowIdx, headers.length, false, est);
            insertarLogoCongreso(workbook, sheet, numCols);
            escribirArchivo(workbook, destino);
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  3. REPORTE DETALLADO DE VISITAS Y ENTREGAS (NOMBRES SEPARADOS)
    // ══════════════════════════════════════════════════════════════

    /**
     * Exporta los resultados de búsqueda de visitas y entregas de carnets,
     * separando Primer/Segundo Apellido y Primer/Segundo Nombre, con logo y bordes negros.
     */
    public void exportarVisitas(List<VisitaResumen> items, String criterioPeriodo, File destino) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Visitas y Entregas");
            sheet.setDisplayGridlines(true);

            EstilosComunes est = new EstilosComunes(workbook);
            String fechaEmision = LocalDate.now().format(FMT_FECHA);
            int numCols = 12;

            prepararEspacioLogo(sheet);
            crearEncabezadoCuatroLineas(
                    sheet, est, numCols,
                    "UNIDAD DE ACTUALIZACIÓN DE DATOS",
                    "REPORTE DE VISITAS Y ENTREGAS DE CARNETS",
                    (criterioPeriodo != null && !criterioPeriodo.isBlank() ? criterioPeriodo.toUpperCase() : "CONSULTA GENERAL"),
                    "FECHA DE EMISIÓN " + fechaEmision
            );

            sheet.createRow(FILAS_LOGO + 4);

            String[] headers = {
                "No.", "ID EMPLEADO", "RENGLÓN",
                "PRIMER APELLIDO", "SEGUNDO APELLIDO",
                "PRIMER NOMBRE", "SEGUNDO NOMBRE",
                "TARJETA ENTREGADA", "FECHA Y HORA",
                "UBICACIÓN FÍSICA", "ATENDIÓ", "COMPROBANTE"
            };
            int headerRowIdx = FILAS_LOGO + 5;
            crearFilaEncabezadoTabla(sheet, headerRowIdx, headers, est.header);

            int rowIdx = headerRowIdx + 1;
            int correlativo = 1;
            int total = (items != null) ? items.size() : 0;
            if (items != null) {
                for (VisitaResumen item : items) {
                    Row row = sheet.createRow(rowIdx++);
                    row.setHeightInPoints(15.5f);

                    Cell cNo = row.createCell(0);
                    cNo.setCellValue(correlativo++);
                    cNo.setCellStyle(est.centro);

                    Cell cEmp = row.createCell(1);
                    cEmp.setCellValue(textoSeguro(item.getEmpleadoId()));
                    cEmp.setCellStyle(est.textoCentro);

                    Cell cReng = row.createCell(2);
                    cReng.setCellValue(textoSeguro(item.getRenglon()));
                    cReng.setCellStyle(est.textoCentro);

                    Cell cApe1 = row.createCell(3);
                    cApe1.setCellValue(textoSeguro(item.getApellido1()));
                    cApe1.setCellStyle(est.textoCentrado);

                    Cell cApe2 = row.createCell(4);
                    cApe2.setCellValue(textoSeguro(item.getApellido2()));
                    cApe2.setCellStyle(est.textoCentrado);

                    Cell cNom1 = row.createCell(5);
                    cNom1.setCellValue(textoSeguro(item.getNombre1()));
                    cNom1.setCellStyle(est.textoCentrado);

                    Cell cNom2 = row.createCell(6);
                    cNom2.setCellValue(textoSeguro(item.getNombre2()));
                    cNom2.setCellStyle(est.textoCentrado);

                    Cell cTarj = row.createCell(7);
                    cTarj.setCellValue(item.getCodigosCarnet() != null && !item.getCodigosCarnet().isBlank()
                            ? item.getCodigosCarnet().strip() : "—");
                    cTarj.setCellStyle(est.textoCentro);

                    Cell cFecha = row.createCell(8);
                    cFecha.setCellValue(item.getFechaVisita() != null ? item.getFechaVisita().format(FMT_FECHA_HORA) : "—");
                    cFecha.setCellStyle(est.centro);

                    Cell cUbic = row.createCell(9);
                    cUbic.setCellValue(textoSeguro(item.getUbicacionFisica()));
                    cUbic.setCellStyle(est.textoCentrado);

                    Cell cAtendio = row.createCell(10);
                    cAtendio.setCellValue(textoSeguro(item.getAtendio()));
                    cAtendio.setCellStyle(est.textoCentrado);

                    Cell cComp = row.createCell(11);
                    cComp.setCellValue(item.isTieneComprobante() ? "FIRMADO" : "PENDIENTE");
                    cComp.setCellStyle(est.centro);
                }
            }

            crearFilaSeparadoraConBordes(sheet, rowIdx++, numCols, est);
            crearFilaTotal(sheet, rowIdx, "TOTAL DE VISITAS EN EL LISTADO:", total, 0, 10, 11, est);

            ajustarColumnasEImpresion(sheet, headerRowIdx, headers.length, true, est);
            insertarLogoCongreso(workbook, sheet, numCols);
            escribirArchivo(workbook, destino);
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  4. BANDEJA DE REPORTES E INCIDENCIAS
    // ══════════════════════════════════════════════════════════════

    /**
     * Exporta la bandeja de reportes e incidencias con logo y bordes negros.
     */
    public void exportarReportes(List<ReporteDetalladoItem> items, File destino) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Bandeja de Reportes");
            sheet.setDisplayGridlines(true);

            EstilosComunes est = new EstilosComunes(workbook);
            int numCols = 8;

            prepararEspacioLogo(sheet);
            crearEncabezadoCuatroLineas(
                    sheet, est, numCols,
                    "UNIDAD DE ACTUALIZACIÓN DE DATOS",
                    "BANDEJA DE REPORTES E INCIDENCIAS",
                    "DIRECCIÓN DE RECURSOS HUMANOS · CONGRESO DE LA REPÚBLICA",
                    "FECHA DE EMISIÓN " + LocalDate.now().format(FMT_FECHA)
            );

            sheet.createRow(FILAS_LOGO + 4);

            String[] headers = {"ID", "Tipo", "Título del Reporte", "Estado", "Período", "Emisor", "Fecha Envío", "Trazas"};
            int headerRowIdx = FILAS_LOGO + 5;
            crearFilaEncabezadoTabla(sheet, headerRowIdx, headers, est.header);

            int rowIdx = headerRowIdx + 1;
            int total = (items != null) ? items.size() : 0;
            if (items != null) {
                for (ReporteDetalladoItem item : items) {
                    Row row = sheet.createRow(rowIdx++);
                    row.setHeightInPoints(15.5f);

                    Cell cellId = row.createCell(0);
                    cellId.setCellValue(item.getIdReporte());
                    cellId.setCellStyle(est.centro);

                    Cell cellTipo = row.createCell(1);
                    cellTipo.setCellValue(textoSeguro(item.getTipoReporte()));
                    cellTipo.setCellStyle(est.centro);

                    Cell cellTitulo = row.createCell(2);
                    cellTitulo.setCellValue(textoSeguro(item.getTitulo()));
                    cellTitulo.setCellStyle(est.textoCentrado);

                    Cell cellEstado = row.createCell(3);
                    cellEstado.setCellValue(textoSeguro(item.getEstado()));
                    cellEstado.setCellStyle(est.centro);

                    Cell cellPeriodo = row.createCell(4);
                    cellPeriodo.setCellValue(textoSeguro(item.getPeriodoTexto()));
                    cellPeriodo.setCellStyle(est.centro);

                    Cell cellEmisor = row.createCell(5);
                    cellEmisor.setCellValue(textoSeguro(item.getNombreEmisor()));
                    cellEmisor.setCellStyle(est.textoCentrado);

                    Cell cellFecha = row.createCell(6);
                    cellFecha.setCellValue(item.getFechaEnvio() != null ? item.getFechaEnvio().format(FMT_FECHA_HORA) : "—");
                    cellFecha.setCellStyle(est.centro);

                    Cell cellCambios = row.createCell(7);
                    cellCambios.setCellValue(item.getTotalCambios());
                    cellCambios.setCellStyle(est.numero);
                }
            }

            crearFilaSeparadoraConBordes(sheet, rowIdx++, numCols, est);
            crearFilaTotal(sheet, rowIdx, "TOTAL DE REPORTES:", total, 0, 6, 7, est);

            ajustarColumnasEImpresion(sheet, headerRowIdx, headers.length, true, est);
            insertarLogoCongreso(workbook, sheet, numCols);
            escribirArchivo(workbook, destino);
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  5. FICHA INDIVIDUAL DE REPORTE
    // ══════════════════════════════════════════════════════════════

    /**
     * Exporta la ficha individual de un reporte con logo, encabezado institucional,
     * metadatos del expediente e historial completo con bordes negros.
     */
    public void exportarFichaReporte(ReporteDetalladoItem reporte, List<HistorialEstadoItem> historial,
                                     File destino) throws IOException {
        if (reporte == null) {
            throw new IllegalArgumentException("El reporte seleccionado no puede ser nulo.");
        }
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Ficha Reporte " + reporte.getIdReporte());
            sheet.setDisplayGridlines(true);

            EstilosComunes est = new EstilosComunes(workbook);
            int numCols = 6;

            prepararEspacioLogo(sheet);
            crearEncabezadoCuatroLineas(
                    sheet, est, numCols,
                    "UNIDAD DE ACTUALIZACIÓN DE DATOS",
                    "FICHA INDIVIDUAL DE REPORTE E INCIDENCIA",
                    "EXPEDIENTE #" + reporte.getIdReporte() + " · ESTADO: " + textoSeguro(reporte.getEstado()),
                    "FECHA DE EMISIÓN " + LocalDate.now().format(FMT_FECHA)
            );

            sheet.createRow(FILAS_LOGO + 4);

            int fila = FILAS_LOGO + 5;
            crearFilaDetalle(sheet, fila++, "ID Reporte:", String.valueOf(reporte.getIdReporte()), est);
            crearFilaDetalle(sheet, fila++, "Tipo:", textoSeguro(reporte.getTipoReporte()), est);
            crearFilaDetalle(sheet, fila++, "Título:", textoSeguro(reporte.getTitulo()), est);
            crearFilaDetalle(sheet, fila++, "Estado:", textoSeguro(reporte.getEstado()), est);
            crearFilaDetalle(sheet, fila++, "Período:", textoSeguro(reporte.getPeriodoTexto()), est);
            crearFilaDetalle(sheet, fila++, "Emisor:", textoSeguro(reporte.getNombreEmisor()), est);
            crearFilaDetalle(sheet, fila++, "Fecha Envío:",
                    reporte.getFechaEnvio() != null ? reporte.getFechaEnvio().format(FMT_FECHA_HORA) : "—", est);
            crearFilaDetalle(sheet, fila++, "Descripción:", textoSeguro(reporte.getDescripcion()), est);

            sheet.createRow(fila++);

            Row rHistTit = sheet.createRow(fila++);
            rHistTit.setHeightInPoints(16.0f);
            Cell cHistTit = rHistTit.createCell(0);
            cHistTit.setCellValue("HISTORIAL DE AUDITORÍA Y TRAZABILIDAD");
            cHistTit.setCellStyle(est.tituloEncabezado);
            sheet.addMergedRegion(new CellRangeAddress(fila - 1, fila - 1, 0, 5));

            String[] hHeaders = {"Fecha/Hora", "Estado Anterior", "Estado Nuevo", "Usuario", "Rol", "Comentario"};
            int headerHistRowIdx = fila++;
            crearFilaEncabezadoTabla(sheet, headerHistRowIdx, hHeaders, est.header);

            if (historial != null) {
                for (HistorialEstadoItem h : historial) {
                    Row rH = sheet.createRow(fila++);
                    rH.setHeightInPoints(15.5f);

                    Cell c0 = rH.createCell(0);
                    c0.setCellValue(h.getFechaCambio() != null ? h.getFechaCambio().format(FMT_FECHA_HORA) : "—");
                    c0.setCellStyle(est.centro);

                    Cell c1 = rH.createCell(1);
                    c1.setCellValue(textoSeguro(h.getEstadoAnterior()));
                    c1.setCellStyle(est.centro);

                    Cell c2 = rH.createCell(2);
                    c2.setCellValue(textoSeguro(h.getEstadoNuevo()));
                    c2.setCellStyle(est.centro);

                    Cell c3 = rH.createCell(3);
                    c3.setCellValue(textoSeguro(h.getNombreUsuario()));
                    c3.setCellStyle(est.textoCentrado);

                    Cell c4 = rH.createCell(4);
                    c4.setCellValue(textoSeguro(h.getRolUsuario()));
                    c4.setCellStyle(est.centro);

                    Cell c5 = rH.createCell(5);
                    c5.setCellValue(textoSeguro(h.getComentario()));
                    c5.setCellStyle(est.textoCentrado);
                }
            }

            ajustarColumnasEImpresion(sheet, FILAS_LOGO + 3, hHeaders.length, false, est);
            insertarLogoCongreso(workbook, sheet, numCols);
            escribirArchivo(workbook, destino);
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  6. BIENES PATRIMONIALES
    // ══════════════════════════════════════════════════════════════

    /**
     * Exporta el resguardo de bienes patrimoniales y su estado físico con logo y bordes negros.
     */
    public void exportarBienes(List<BienItem> items, File destino) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Bienes Patrimoniales");
            sheet.setDisplayGridlines(true);

            EstilosComunes est = new EstilosComunes(workbook);
            int numCols = 8;

            prepararEspacioLogo(sheet);
            crearEncabezadoCuatroLineas(
                    sheet, est, numCols,
                    "UNIDAD DE ACTUALIZACIÓN DE DATOS",
                    "RESGUARDO DE BIENES PATRIMONIALES",
                    "DIRECCIÓN DE RECURSOS HUMANOS · CONGRESO DE LA REPÚBLICA",
                    "FECHA DE EMISIÓN " + LocalDate.now().format(FMT_FECHA)
            );

            sheet.createRow(FILAS_LOGO + 4);

            String[] headers = {"No. Bien", "Denominación", "Descripción", "No. Serie", "Valor (Q)", "Verificación", "Estado Físico", "Observaciones"};
            int headerRowIdx = FILAS_LOGO + 5;
            crearFilaEncabezadoTabla(sheet, headerRowIdx, headers, est.header);

            int rowIdx = headerRowIdx + 1;
            BigDecimal totalValor = BigDecimal.ZERO;
            if (items != null) {
                for (BienItem item : items) {
                    Row row = sheet.createRow(rowIdx++);
                    row.setHeightInPoints(15.5f);

                    Cell cNoBien = row.createCell(0);
                    cNoBien.setCellValue(textoSeguro(item.getNoBien()));
                    cNoBien.setCellStyle(est.textoCentro);

                    Cell cDenom = row.createCell(1);
                    cDenom.setCellValue(textoSeguro(item.getDenominacion()));
                    cDenom.setCellStyle(est.textoCentrado);

                    Cell cDesc = row.createCell(2);
                    cDesc.setCellValue(textoSeguro(item.getDescripcion()));
                    cDesc.setCellStyle(est.textoCentrado);

                    Cell cSerie = row.createCell(3);
                    cSerie.setCellValue(textoSeguro(item.getNoSerie()));
                    cSerie.setCellStyle(est.textoCentro);

                    Cell cValor = row.createCell(4);
                    BigDecimal val = item.getValor() != null ? item.getValor() : BigDecimal.ZERO;
                    totalValor = totalValor.add(val);
                    cValor.setCellValue(val.doubleValue());
                    cValor.setCellStyle(est.moneda);

                    Cell cVerif = row.createCell(5);
                    cVerif.setCellValue(textoSeguro(item.getVerificacion()));
                    cVerif.setCellStyle(est.centro);

                    Cell cEstado = row.createCell(6);
                    cEstado.setCellValue(textoSeguro(item.getEstadoFisico()));
                    cEstado.setCellStyle(est.centro);

                    Cell cObs = row.createCell(7);
                    cObs.setCellValue(textoSeguro(item.getObservaciones()));
                    cObs.setCellStyle(est.textoCentrado);
                }
            }

            crearFilaSeparadoraConBordes(sheet, rowIdx++, numCols, est);

            Row rTotal = sheet.createRow(rowIdx);
            rTotal.setHeightInPoints(24);
            Cell lblTotal = rTotal.createCell(0);
            lblTotal.setCellValue("TOTAL BIENES LISTADOS (" + (items != null ? items.size() : 0) + ") · VALOR TOTAL:");
            lblTotal.setCellStyle(est.totalLabel);
            for (int i = 1; i <= 3; i++) {
                rTotal.createCell(i).setCellStyle(est.totalLabel);
            }
            CellRangeAddress regLabel = new CellRangeAddress(rowIdx, rowIdx, 0, 3);
            sheet.addMergedRegion(regLabel);

            Cell valTotal = rTotal.createCell(4);
            valTotal.setCellValue(totalValor.doubleValue());
            valTotal.setCellStyle(est.totalMoneda);

            ajustarColumnasEImpresion(sheet, headerRowIdx, headers.length, true, est);
            insertarLogoCongreso(workbook, sheet, numCols);
            escribirArchivo(workbook, destino);
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  7. CONTROL DE AUSENCIAS Y VACACIONES
    // ══════════════════════════════════════════════════════════════

    /**
     * Exporta la programación de ausencias/vacaciones con logo y bordes negros.
     */
    public void exportarAusencias(List<SolicitudAusenciaItem> items, String periodoTexto,
                                  File destino) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Ausencias y Vacaciones");
            sheet.setDisplayGridlines(true);

            EstilosComunes est = new EstilosComunes(workbook);
            int numCols = 8;

            prepararEspacioLogo(sheet);
            crearEncabezadoCuatroLineas(
                    sheet, est, numCols,
                    "UNIDAD DE ACTUALIZACIÓN DE DATOS",
                    "CONTROL DE AUSENCIAS Y PROGRAMACIÓN DE VACACIONES",
                    (periodoTexto != null && !periodoTexto.isBlank() ? periodoTexto.toUpperCase() : "REGISTRO GENERAL"),
                    "FECHA DE EMISIÓN " + LocalDate.now().format(FMT_FECHA)
            );

            sheet.createRow(FILAS_LOGO + 4);

            String[] headers = {"ID", "Persona", "Tipo", "Inicio", "Fin", "Días Háb.", "Estado", "Motivo"};
            int headerRowIdx = FILAS_LOGO + 5;
            crearFilaEncabezadoTabla(sheet, headerRowIdx, headers, est.header);

            int rowIdx = headerRowIdx + 1;
            int total = (items != null) ? items.size() : 0;
            if (items != null) {
                for (SolicitudAusenciaItem item : items) {
                    Row row = sheet.createRow(rowIdx++);
                    row.setHeightInPoints(15.5f);

                    Cell c0 = row.createCell(0);
                    c0.setCellValue(item.getIdSolicitud());
                    c0.setCellStyle(est.centro);

                    Cell c1 = row.createCell(1);
                    c1.setCellValue(textoSeguro(item.getNombrePersona()));
                    c1.setCellStyle(est.textoCentrado);

                    Cell c2 = row.createCell(2);
                    c2.setCellValue(textoSeguro(item.getTipoSolicitudTexto()));
                    c2.setCellStyle(est.centro);

                    Cell c3 = row.createCell(3);
                    c3.setCellValue(item.getFechaInicio() != null ? item.getFechaInicio().format(FMT_FECHA) : "—");
                    c3.setCellStyle(est.centro);

                    Cell c4 = row.createCell(4);
                    c4.setCellValue(item.getFechaFin() != null ? item.getFechaFin().format(FMT_FECHA) : "—");
                    c4.setCellStyle(est.centro);

                    Cell c5 = row.createCell(5);
                    c5.setCellValue(item.getDiasHabiles());
                    c5.setCellStyle(est.numero);

                    Cell c6 = row.createCell(6);
                    c6.setCellValue(textoSeguro(item.getEstado()));
                    c6.setCellStyle(est.centro);

                    Cell c7 = row.createCell(7);
                    c7.setCellValue(textoSeguro(item.getMotivo()));
                    c7.setCellStyle(est.textoCentrado);
                }
            }

            crearFilaSeparadoraConBordes(sheet, rowIdx++, numCols, est);
            crearFilaTotal(sheet, rowIdx, "TOTAL DE SOLICITUDES:", total, 0, 6, 7, est);

            ajustarColumnasEImpresion(sheet, headerRowIdx, headers.length, true, est);
            insertarLogoCongreso(workbook, sheet, numCols);
            escribirArchivo(workbook, destino);
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  HELPERS DE LOGO, ENCABEZADO, BORDES E IMPRESIÓN
    // ══════════════════════════════════════════════════════════════

    /**
     * Crea las filas 0..7 con altura fija para alojar la imagen del Congreso
     * sin aplastarla ni encimar texto (idéntico al espaciado de ENVIO OCTUBRE RENGLON 011).
     */
    private void prepararEspacioLogo(Sheet sheet) {
        for (int r = 0; r < FILAS_LOGO; r++) {
            Row row = sheet.createRow(r);
            row.setHeightInPoints(15.0f);
        }
    }

    /**
     * Inserta el membrete oficial del Congreso centrado horizontalmente sobre el ancho
     * real de la tabla y dentro de las filas 0..7, preservando siempre su proporción original.
     */
    private void insertarLogoCongreso(Workbook workbook, Sheet sheet, int numCols) {
        byte[] imageBytes;
        try (InputStream is = ExcelExportService.class.getResourceAsStream(LOGO_MEMBRETE_PATH)) {
            if (is == null) return;
            imageBytes = is.readAllBytes();
        } catch (IOException e) {
            return;
        }

        int[] dim = obtenerDimensionesPng(imageBytes);
        double ratio = (double) dim[0] / dim[1];

        // Calcular ancho total de la tabla en píxeles (las columnas ya fueron ajustadas)
        double totalWidthPx = 0;
        for (int c = 0; c < numCols; c++) {
            totalWidthPx += sheet.getColumnWidthInPixels(c);
        }

        // Alto disponible en filas 0..7 (8 filas de 15pt ≈ 160px); usamos ~108px (~1.44 in) con margen
        double maxHeightPx = 108.0;
        double maxWidthPx = Math.max(200.0, totalWidthPx - 20.0);

        double targetHeightPx = maxHeightPx;
        double targetWidthPx = targetHeightPx * ratio;
        if (targetWidthPx > maxWidthPx) {
            targetWidthPx = maxWidthPx;
            targetHeightPx = targetWidthPx / ratio;
        }

        double startXPx = Math.max(0.0, (totalWidthPx - targetWidthPx) / 2.0);
        double endXPx = startXPx + targetWidthPx;
        double startYPx = 4.0;
        double endYPx = startYPx + targetHeightPx;

        int[] posInicio = ubicarEnColumnas(sheet, numCols, startXPx);
        int[] posFin = ubicarEnColumnas(sheet, numCols, endXPx);
        int[] rowInicio = ubicarEnFilasLogo(sheet, startYPx);
        int[] rowFin = ubicarEnFilasLogo(sheet, endYPx);

        int pictureIdx = workbook.addPicture(imageBytes, Workbook.PICTURE_TYPE_PNG);
        Drawing<?> drawing = sheet.createDrawingPatriarch();
        XSSFClientAnchor anchor = new XSSFClientAnchor(
                posInicio[1], rowInicio[1],
                posFin[1], rowFin[1],
                posInicio[0], rowInicio[0],
                posFin[0], rowFin[0]
        );
        anchor.setAnchorType(ClientAnchor.AnchorType.MOVE_AND_RESIZE);
        drawing.createPicture(anchor, pictureIdx);
    }

    private int[] ubicarEnColumnas(Sheet sheet, int numCols, double targetXPx) {
        double acum = 0;
        for (int c = 0; c < numCols; c++) {
            double colPx = sheet.getColumnWidthInPixels(c);
            if (acum + colPx >= targetXPx || c == numCols - 1) {
                int dxEmu = (int) Math.round(Math.min(colPx, Math.max(0.0, targetXPx - acum)) * Units.EMU_PER_PIXEL);
                return new int[]{c, dxEmu};
            }
            acum += colPx;
        }
        return new int[]{numCols - 1, 0};
    }

    private int[] ubicarEnFilasLogo(Sheet sheet, double targetYPx) {
        double acum = 0;
        for (int r = 0; r < FILAS_LOGO; r++) {
            Row row = sheet.getRow(r);
            double rowPx = (row != null ? row.getHeightInPoints() : 15.0f) * 96.0 / 72.0;
            if (acum + rowPx >= targetYPx || r == FILAS_LOGO - 1) {
                int dyEmu = (int) Math.round(Math.min(rowPx, Math.max(0.0, targetYPx - acum)) * Units.EMU_PER_PIXEL);
                return new int[]{r, dyEmu};
            }
            acum += rowPx;
        }
        return new int[]{FILAS_LOGO - 1, 0};
    }

    private int[] obtenerDimensionesPng(byte[] bytes) {
        // Cabecera PNG estándar: bytes 16..19 = ancho, bytes 20..23 = alto
        if (bytes != null && bytes.length >= 24
                && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
            int w = ((bytes[16] & 0xFF) << 24) | ((bytes[17] & 0xFF) << 16)
                  | ((bytes[18] & 0xFF) << 8)  | (bytes[19] & 0xFF);
            int h = ((bytes[20] & 0xFF) << 24) | ((bytes[21] & 0xFF) << 16)
                  | ((bytes[22] & 0xFF) << 8)  | (bytes[23] & 0xFF);
            if (w > 0 && h > 0) {
                return new int[]{w, h};
            }
        }
        return new int[]{705, 187};
    }

    private void crearEncabezadoCuatroLineas(Sheet sheet, EstilosComunes est, int numCols,
                                             String linea1, String linea2, String linea3, String linea4) {
        int lastCol = Math.max(numCols - 1, 1);
        String[] lineas = {linea1, linea2, linea3, linea4};

        for (int i = 0; i < 4; i++) {
            int rowIdx = FILAS_LOGO + i;
            Row r = sheet.createRow(rowIdx);
            r.setHeightInPoints(15.5f);
            Cell c = r.createCell(0);
            c.setCellValue(lineas[i]);
            c.setCellStyle(est.tituloEncabezado);
            sheet.addMergedRegion(new CellRangeAddress(rowIdx, rowIdx, 0, lastCol));
        }
    }

    private void crearFilaEncabezadoTabla(Sheet sheet, int rowIdx, String[] headers, CellStyle headerStyle) {
        Row rHeaders = sheet.createRow(rowIdx);
        rHeaders.setHeightInPoints(20);
        for (int i = 0; i < headers.length; i++) {
            Cell cell = rHeaders.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
    }

    private void crearFilaSeparadoraConBordes(Sheet sheet, int rowIdx, int numCols, EstilosComunes est) {
        Row row = sheet.createRow(rowIdx);
        row.setHeightInPoints(18.0f);
        for (int i = 0; i < numCols; i++) {
            Cell c = row.createCell(i);
            c.setCellValue("");
            c.setCellStyle(est.textoCentrado);
        }
    }

    private void crearFilaTotal(Sheet sheet, int rowIdx, String textoTotal, int valor,
                                int startCol, int endLabelCol, int valCol, EstilosComunes est) {
        Row rTotal = sheet.createRow(rowIdx);
        rTotal.setHeightInPoints(24);

        Cell lblTotal = rTotal.createCell(startCol);
        lblTotal.setCellValue(textoTotal);
        lblTotal.setCellStyle(est.totalLabel);
        for (int i = startCol + 1; i <= endLabelCol; i++) {
            rTotal.createCell(i).setCellStyle(est.totalLabel);
        }
        sheet.addMergedRegion(new CellRangeAddress(rowIdx, rowIdx, startCol, endLabelCol));

        Cell valTotal = rTotal.createCell(valCol);
        valTotal.setCellValue(valor);
        valTotal.setCellStyle(est.totalNumero);
    }

    private void crearFilaDetalle(Sheet sheet, int rowIdx, String label, String valor, EstilosComunes est) {
        Row row = sheet.createRow(rowIdx);
        row.setHeightInPoints(22);
        Cell cLabel = row.createCell(0);
        cLabel.setCellValue(label);
        cLabel.setCellStyle(est.detalleEtiqueta);

        Cell cValor = row.createCell(1);
        cValor.setCellValue(valor != null && !valor.isBlank() ? valor : "—");
        cValor.setCellStyle(est.textoCentrado);
        for (int i = 2; i <= 5; i++) {
            row.createCell(i).setCellStyle(est.textoCentrado);
        }
        CellRangeAddress reg = new CellRangeAddress(rowIdx, rowIdx, 1, 5);
        sheet.addMergedRegion(reg);
        aplicarBordeContornoFinoNegro(sheet, reg);
    }

    private static void aplicarBordeContornoFinoNegro(Sheet sheet, CellRangeAddress region) {
        RegionUtil.setBorderTop(BorderStyle.THIN, region, sheet);
        RegionUtil.setBorderBottom(BorderStyle.THIN, region, sheet);
        RegionUtil.setBorderLeft(BorderStyle.THIN, region, sheet);
        RegionUtil.setBorderRight(BorderStyle.THIN, region, sheet);
        RegionUtil.setTopBorderColor(IndexedColors.BLACK.getIndex(), region, sheet);
        RegionUtil.setBottomBorderColor(IndexedColors.BLACK.getIndex(), region, sheet);
        RegionUtil.setLeftBorderColor(IndexedColors.BLACK.getIndex(), region, sheet);
        RegionUtil.setRightBorderColor(IndexedColors.BLACK.getIndex(), region, sheet);
    }

    private void ajustarColumnasEImpresion(Sheet sheet, int headerRowIdx, int numCols,
                                           boolean landscape, EstilosComunes est) {
        ajustarAnchosColumnas(sheet, numCols, est);
        ajustarAltosFilas(sheet, est);

        // Repetir el logo + membrete + cabecera en todas las páginas impresas
        sheet.setRepeatingRows(CellRangeAddress.valueOf("1:" + (headerRowIdx + 1)));

        sheet.setHorizontallyCenter(true);
        sheet.setFitToPage(true);
        PrintSetup ps = sheet.getPrintSetup();
        ps.setPaperSize(PrintSetup.LETTER_PAPERSIZE);
        ps.setLandscape(landscape);
        ps.setFitWidth((short) 1);
        ps.setFitHeight((short) 0);
    }

    private void ajustarAnchosColumnas(Sheet sheet, int numCols, EstilosComunes est) {
        int[] widths = new int[numCols];
        for (int c = 0; c < numCols; c++) {
            sheet.autoSizeColumn(c, false);
            int poiWidth = sheet.getColumnWidth(c);
            int charWidthMax = calcularAnchoPorTextoColumna(sheet, c, est);
            int minAncho = (c == 0) ? 2300 : 3500;
            widths[c] = Math.min(Math.max(Math.max(poiWidth + 1150, charWidthMax), minAncho), 17500);
        }

        // Asegurar que celdas combinadas (encabezados de 4 líneas, totales y ficha) tengan ancho suficiente
        for (CellRangeAddress reg : sheet.getMergedRegions()) {
            if (reg.getFirstRow() < FILAS_LOGO) continue;
            int c1 = reg.getFirstColumn();
            int c2 = Math.min(reg.getLastColumn(), numCols - 1);
            if (c1 < 0 || c2 < c1) continue;

            Row row = sheet.getRow(reg.getFirstRow());
            Cell cell = (row != null) ? row.getCell(c1) : null;
            String texto = obtenerTextoVisibleCelda(cell);
            if (texto.isEmpty()) continue;

            boolean esNegrita = cell.getCellStyle().equals(est.header)
                    || cell.getCellStyle().equals(est.totalLabel)
                    || cell.getCellStyle().equals(est.tituloEncabezado)
                    || cell.getCellStyle().equals(est.detalleEtiqueta);
            int maxLineLen = obtenerLongitudMaximaLinea(texto);
            int anchoNecesario = Math.min(Math.min(maxLineLen, 75) * (esNegrita ? 315 : 285) + 1200, 24500);

            int sumaActual = 0;
            for (int c = c1; c <= c2; c++) {
                sumaActual += widths[c];
            }
            if (sumaActual < anchoNecesario) {
                int inicioDist = (c1 == 0 && c2 > 0) ? 1 : c1;
                int colsDist = c2 - inicioDist + 1;
                int extraPorCol = (int) Math.ceil((double) (anchoNecesario - sumaActual) / colsDist);
                for (int c = inicioDist; c <= c2; c++) {
                    widths[c] = Math.min(widths[c] + extraPorCol, 18000);
                }
            }
        }

        for (int c = 0; c < numCols; c++) {
            sheet.setColumnWidth(c, widths[c]);
        }
    }

    private int calcularAnchoPorTextoColumna(Sheet sheet, int colIdx, EstilosComunes est) {
        int maxAncho = 0;
        for (int r = FILAS_LOGO; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null) continue;
            Cell cell = row.getCell(colIdx);
            if (cell == null || esCeldaCombinadaHorizontal(sheet, r, colIdx)) continue;

            String texto = obtenerTextoVisibleCelda(cell);
            if (texto.isEmpty()) continue;

            boolean esNegrita = cell.getCellStyle().equals(est.header)
                    || cell.getCellStyle().equals(est.totalLabel)
                    || cell.getCellStyle().equals(est.detalleEtiqueta)
                    || cell.getCellStyle().equals(est.totalNumero)
                    || cell.getCellStyle().equals(est.totalMoneda);
            int maxLineLen = obtenerLongitudMaximaLinea(texto);
            int factor = esNegrita ? 315 : 285;
            int ancho = Math.min(maxLineLen, 56) * factor + 1150;
            if (ancho > maxAncho) {
                maxAncho = ancho;
            }
        }
        return maxAncho;
    }

    private void ajustarAltosFilas(Sheet sheet, EstilosComunes est) {
        // Solo ajustamos desde FILAS_LOGO en adelante; filas 0..7 del logo permanecen fijas en 15pt
        for (int r = FILAS_LOGO; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null) continue;

            if (row.getFirstCellNum() < 0) {
                row.setHeightInPoints(14.0f);
                continue;
            }

            float altoBase = 22.0f;
            boolean soloEspaciador = true;
            int maxLineas = 1;

            for (int c = row.getFirstCellNum(); c < row.getLastCellNum(); c++) {
                Cell cell = row.getCell(c);
                if (cell == null) continue;

                CellStyle st = cell.getCellStyle();
                if (st.equals(est.header)) {
                    altoBase = Math.max(altoBase, 26.0f);
                } else if (st.equals(est.totalLabel) || st.equals(est.totalNumero) || st.equals(est.totalMoneda)) {
                    altoBase = Math.max(altoBase, 24.0f);
                } else if (st.equals(est.tituloEncabezado)) {
                    altoBase = Math.max(altoBase, 19.0f);
                }

                String texto = obtenerTextoVisibleCelda(cell);
                if (texto.isEmpty()) continue;
                soloEspaciador = false;

                CellRangeAddress reg = buscarRegionCombinadaInicio(sheet, r, c);
                int anchoDisponible = 0;
                if (reg != null) {
                    for (int mc = reg.getFirstColumn(); mc <= reg.getLastColumn(); mc++) {
                        anchoDisponible += sheet.getColumnWidth(mc);
                    }
                } else if (!esCeldaCombinadaHorizontal(sheet, r, c)) {
                    anchoDisponible = sheet.getColumnWidth(c);
                } else {
                    continue;
                }

                boolean esNegrita = st.equals(est.header) || st.equals(est.totalLabel)
                        || st.equals(est.tituloEncabezado) || st.equals(est.detalleEtiqueta);
                int charsPorLinea = Math.max(8, (anchoDisponible - 450) / (esNegrita ? 300 : 270));
                int lineas = contarLineasEnvueltas(texto, charsPorLinea);
                if (lineas > maxLineas) {
                    maxLineas = lineas;
                }
            }

            if (soloEspaciador && altoBase == 22.0f) {
                row.setHeightInPoints(18.0f);
            } else {
                float altoPorLineas = (maxLineas > 1) ? (maxLineas * 16.0f + 10.0f) : altoBase;
                row.setHeightInPoints(Math.max(altoBase, altoPorLineas));
            }
        }
    }

    private CellRangeAddress buscarRegionCombinadaInicio(Sheet sheet, int rowIdx, int colIdx) {
        for (CellRangeAddress reg : sheet.getMergedRegions()) {
            if (reg.getFirstRow() == rowIdx && reg.getFirstColumn() == colIdx) {
                return reg;
            }
        }
        return null;
    }

    private boolean esCeldaCombinadaHorizontal(Sheet sheet, int rowIdx, int colIdx) {
        for (CellRangeAddress reg : sheet.getMergedRegions()) {
            if (rowIdx >= reg.getFirstRow() && rowIdx <= reg.getLastRow()
                    && colIdx >= reg.getFirstColumn() && colIdx <= reg.getLastColumn()
                    && reg.getLastColumn() > reg.getFirstColumn()) {
                return true;
            }
        }
        return false;
    }

    private String obtenerTextoVisibleCelda(Cell cell) {
        if (cell == null) return "";
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue() != null ? cell.getStringCellValue().strip() : "";
            case NUMERIC -> {
                String fmt = cell.getCellStyle() != null ? cell.getCellStyle().getDataFormatString() : "";
                double v = cell.getNumericCellValue();
                if (fmt != null && fmt.contains("Q")) {
                    yield String.format("Q %,.2f", v);
                }
                yield String.format("%,d", Math.round(v));
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> "";
        };
    }

    private int obtenerLongitudMaximaLinea(String texto) {
        int max = 0;
        for (String linea : texto.split("\\R", -1)) {
            if (linea.length() > max) {
                max = linea.length();
            }
        }
        return max;
    }

    private int contarLineasEnvueltas(String texto, int charsPorLinea) {
        if (texto == null || texto.isEmpty()) return 1;
        int maxChars = Math.max(8, charsPorLinea);
        int totalLineas = 0;
        for (String parrafo : texto.split("\\R", -1)) {
            if (parrafo.isEmpty()) {
                totalLineas++;
                continue;
            }
            String[] palabras = parrafo.split("\\s+");
            int lineasParrafo = 1;
            int lenActual = 0;
            for (String palabra : palabras) {
                if (palabra.isEmpty()) continue;
                if (lenActual == 0) {
                    if (palabra.length() <= maxChars) {
                        lenActual = palabra.length();
                    } else {
                        int extra = (palabra.length() - 1) / maxChars;
                        lineasParrafo += extra;
                        lenActual = palabra.length() - (extra * maxChars);
                    }
                } else if (lenActual + 1 + palabra.length() <= maxChars) {
                    lenActual += 1 + palabra.length();
                } else {
                    lineasParrafo++;
                    if (palabra.length() <= maxChars) {
                        lenActual = palabra.length();
                    } else {
                        int extra = (palabra.length() - 1) / maxChars;
                        lineasParrafo += extra;
                        lenActual = palabra.length() - (extra * maxChars);
                    }
                }
            }
            totalLineas += lineasParrafo;
        }
        return Math.max(1, totalLineas);
    }

    private void escribirArchivo(Workbook workbook, File destino) throws IOException {
        Path destinoPath = destino.toPath().toAbsolutePath();
        String nombre = destinoPath.getFileName().toString();
        if (!nombre.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            nombre = nombre + ".xlsx";
        }
        Path archivoFinal = destinoPath.resolveSibling(nombre);
        Path carpeta = archivoFinal.getParent();
        if (carpeta != null) {
            Files.createDirectories(carpeta);
        }
        try (FileOutputStream fos = new FileOutputStream(archivoFinal.toFile())) {
            workbook.write(fos);
        }
    }

    /**
     * Evita que un valor de texto se interprete como formula al abrir el libro
     * (inyeccion de formulas). Los valores numericos se escriben como numeros
     * y no pasan por este metodo.
     */
    private String textoSeguro(String texto) {
        if (texto == null) {
            return "";
        }
        String limpio = texto.strip();
        if (limpio.isEmpty()) {
            return "";
        }
        char primero = limpio.charAt(0);
        if (primero == '=' || primero == '+' || primero == '-' || primero == '@'
                || primero == '\t' || primero == '\r') {
            return "'" + limpio;
        }
        return limpio;
    }

    // ══════════════════════════════════════════════════════════════
    //  CLASE INTERNA DE ESTILOS (BORDES NEGROS Y RELLENO #33CCFF)
    // ══════════════════════════════════════════════════════════════

    private static class EstilosComunes {
        final CellStyle tituloEncabezado;
        final CellStyle header;
        final CellStyle textoCentrado;
        final CellStyle centro;
        final CellStyle textoCentro;
        final CellStyle numero;
        final CellStyle moneda;
        final CellStyle detalleEtiqueta;
        final CellStyle totalLabel;
        final CellStyle totalNumero;
        final CellStyle totalMoneda;

        EstilosComunes(Workbook wb) {
            short formatTexto = wb.createDataFormat().getFormat("@");
            short formatEntero = wb.createDataFormat().getFormat("#,##0");
            short formatMoneda = wb.createDataFormat().getFormat("Q #,##0.00");

            // Título de 4 líneas centrado, negrita, Calibri 11 (igual a ENVIO OCTUBRE RENGLON 011)
            tituloEncabezado = wb.createCellStyle();
            Font fTit = wb.createFont();
            fTit.setFontName("Calibri");
            fTit.setFontHeightInPoints((short) 11);
            fTit.setBold(true);
            fTit.setColor(IndexedColors.BLACK.getIndex());
            tituloEncabezado.setFont(fTit);
            tituloEncabezado.setAlignment(HorizontalAlignment.CENTER);
            tituloEncabezado.setVerticalAlignment(VerticalAlignment.CENTER);
            tituloEncabezado.setWrapText(true);

            // Cabecera de columnas: relleno #33CCFF, negrita negra, borde superior MEDIUM negro y laterales/inferior THIN negro
            header = wb.createCellStyle();
            Font fHead = wb.createFont();
            fHead.setFontName("Calibri");
            fHead.setFontHeightInPoints((short) 11);
            fHead.setBold(true);
            fHead.setColor(IndexedColors.BLACK.getIndex());
            header.setFont(fHead);
            header.setAlignment(HorizontalAlignment.CENTER);
            header.setVerticalAlignment(VerticalAlignment.CENTER);
            header.setWrapText(true);
            aplicarRellenoCeleste(header);
            aplicarBordesNegrosFinos(header);
            header.setBorderTop(BorderStyle.MEDIUM);
            header.setTopBorderColor(IndexedColors.BLACK.getIndex());

            // Dato texto centrado horizontal y verticalmente con ajuste de línea
            textoCentrado = crearBaseDato(wb);
            textoCentrado.setAlignment(HorizontalAlignment.CENTER);
            textoCentrado.setWrapText(true);

            // Dato general centrado con ajuste de línea
            centro = crearBaseDato(wb);
            centro.setAlignment(HorizontalAlignment.CENTER);
            centro.setWrapText(true);

            // Dato texto forzado (@) centrado (IDs y tarjetas con ceros a la izquierda)
            textoCentro = crearBaseDato(wb);
            textoCentro.setAlignment(HorizontalAlignment.CENTER);
            textoCentro.setDataFormat(formatTexto);
            textoCentro.setWrapText(true);

            // Número entero centrado
            numero = crearBaseDato(wb);
            numero.setAlignment(HorizontalAlignment.CENTER);
            numero.setDataFormat(formatEntero);

            // Moneda centrada
            moneda = crearBaseDato(wb);
            moneda.setAlignment(HorizontalAlignment.CENTER);
            moneda.setDataFormat(formatMoneda);

            // Etiqueta en ficha de detalle: relleno #33CCFF, negrita negra centrada, borde negro fino
            detalleEtiqueta = crearBaseDato(wb);
            Font fDet = wb.createFont();
            fDet.setFontName("Calibri");
            fDet.setFontHeightInPoints((short) 11);
            fDet.setBold(true);
            fDet.setColor(IndexedColors.BLACK.getIndex());
            detalleEtiqueta.setFont(fDet);
            detalleEtiqueta.setAlignment(HorizontalAlignment.CENTER);
            detalleEtiqueta.setWrapText(true);
            aplicarRellenoCeleste(detalleEtiqueta);

            // Totales al pie: etiqueta #33CCFF y cifras en blanco, negrita negra centrada, bordes MEDIUM negros
            Font fTot = wb.createFont();
            fTot.setFontName("Calibri");
            fTot.setFontHeightInPoints((short) 11);
            fTot.setBold(true);
            fTot.setColor(IndexedColors.BLACK.getIndex());

            totalLabel = wb.createCellStyle();
            totalLabel.setFont(fTot);
            totalLabel.setAlignment(HorizontalAlignment.CENTER);
            totalLabel.setVerticalAlignment(VerticalAlignment.CENTER);
            totalLabel.setWrapText(true);
            aplicarRellenoCeleste(totalLabel);
            aplicarBordesNegrosMedios(totalLabel);

            totalNumero = wb.createCellStyle();
            totalNumero.setFont(fTot);
            totalNumero.setAlignment(HorizontalAlignment.CENTER);
            totalNumero.setVerticalAlignment(VerticalAlignment.CENTER);
            totalNumero.setDataFormat(formatEntero);
            aplicarBordesNegrosMedios(totalNumero);

            totalMoneda = wb.createCellStyle();
            totalMoneda.setFont(fTot);
            totalMoneda.setAlignment(HorizontalAlignment.CENTER);
            totalMoneda.setVerticalAlignment(VerticalAlignment.CENTER);
            totalMoneda.setDataFormat(formatMoneda);
            aplicarBordesNegrosMedios(totalMoneda);
        }

        private CellStyle crearBaseDato(Workbook wb) {
            CellStyle s = wb.createCellStyle();
            Font f = wb.createFont();
            f.setFontName("Calibri");
            f.setFontHeightInPoints((short) 11);
            f.setColor(IndexedColors.BLACK.getIndex());
            s.setFont(f);
            s.setVerticalAlignment(VerticalAlignment.CENTER);
            aplicarBordesNegrosFinos(s);
            return s;
        }

        private static void aplicarRellenoCeleste(CellStyle style) {
            if (style instanceof XSSFCellStyle xssfStyle) {
                xssfStyle.setFillForegroundColor(new XSSFColor(RGB_CELESTE_ENCABEZADO));
            } else {
                style.setFillForegroundColor(IndexedColors.SKY_BLUE.getIndex());
            }
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }

        private static void aplicarBordesNegrosFinos(CellStyle style) {
            short black = IndexedColors.BLACK.getIndex();
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
            style.setTopBorderColor(black);
            style.setBottomBorderColor(black);
            style.setLeftBorderColor(black);
            style.setRightBorderColor(black);
        }

        private static void aplicarBordesNegrosMedios(CellStyle style) {
            short black = IndexedColors.BLACK.getIndex();
            style.setBorderTop(BorderStyle.MEDIUM);
            style.setBorderBottom(BorderStyle.MEDIUM);
            style.setBorderLeft(BorderStyle.MEDIUM);
            style.setBorderRight(BorderStyle.MEDIUM);
            style.setTopBorderColor(black);
            style.setBottomBorderColor(black);
            style.setLeftBorderColor(black);
            style.setRightBorderColor(black);
        }
    }
}
