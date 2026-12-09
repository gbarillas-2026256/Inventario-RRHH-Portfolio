package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.FileInputStream;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.util.Units;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFPicture;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.gbarillas.inventariorrhh.model.BienItem;
import org.gbarillas.inventariorrhh.model.ConstanciaCarnetItem;
import org.gbarillas.inventariorrhh.model.HistorialEstadoItem;
import org.gbarillas.inventariorrhh.model.InventarioMensualItem;
import org.gbarillas.inventariorrhh.model.ReporteDetalladoItem;
import org.gbarillas.inventariorrhh.model.SolicitudAusenciaItem;
import org.gbarillas.inventariorrhh.model.VisitaResumen;
import org.gbarillas.inventariorrhh.service.ExcelExportService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ExcelExportServiceTest {

    @TempDir
    Path tempDir;

    private void verificarRellenoCelesteYBordeNegro(CellStyle style, BorderStyle topBorder) {
        assertEquals(FillPatternType.SOLID_FOREGROUND, style.getFillPattern(),
                "La cabecera o etiqueta debe tener relleno sólido #33CCFF");
        assertTrue(style instanceof XSSFCellStyle, "El estilo debe ser XSSFCellStyle");
        XSSFColor fillColor = ((XSSFCellStyle) style).getFillForegroundXSSFColor();
        assertNotNull(fillColor, "El color de relleno no debe ser nulo");
        assertEquals("FF33CCFF", fillColor.getARGBHex(), "El color de relleno debe ser #33CCFF");
        assertEquals(topBorder, style.getBorderTop());
        assertEquals(IndexedColors.BLACK.getIndex(), style.getTopBorderColor());
        assertEquals(IndexedColors.BLACK.getIndex(), style.getBottomBorderColor());
        assertEquals(IndexedColors.BLACK.getIndex(), style.getLeftBorderColor());
        assertEquals(IndexedColors.BLACK.getIndex(), style.getRightBorderColor());
    }

    private void verificarPlantillaOficial(XSSFSheet sheet, int headerRowIdx, int dataRowIdx,
                                           Integer totalRowIdx, int totalLabelLastCol, int totalValCol) {
        // 1. Verificar imagen incrustada del Congreso y que mantenga exactamente su tamaño (~407.6 x 108 px)
        XSSFDrawing drawing = sheet.getDrawingPatriarch();
        assertNotNull(drawing, "La hoja debe contener el membrete gráfico del Congreso");
        List<XSSFPicture> pics = drawing.getShapes().stream()
                .filter(s -> s instanceof XSSFPicture)
                .map(s -> (XSSFPicture) s)
                .toList();
        assertEquals(1, pics.size(), "Debe existir exactamente 1 imagen incrustada del Congreso");

        for (int r = 0; r < 8; r++) {
            assertEquals(15.0f, sheet.getRow(r).getHeightInPoints(), 0.05f,
                    "Las filas del logo deben permanecer fijas en 15pt");
        }
        XSSFClientAnchor anchor = pics.get(0).getClientAnchor();
        double startX = 0;
        for (int c = 0; c < anchor.getCol1(); c++) {
            startX += sheet.getColumnWidthInPixels(c);
        }
        startX += anchor.getDx1() / (double) Units.EMU_PER_PIXEL;
        double endX = 0;
        for (int c = 0; c < anchor.getCol2(); c++) {
            endX += sheet.getColumnWidthInPixels(c);
        }
        endX += anchor.getDx2() / (double) Units.EMU_PER_PIXEL;
        double logoWidthPx = endX - startX;

        double startY = 0;
        for (int r = 0; r < anchor.getRow1(); r++) {
            startY += sheet.getRow(r).getHeightInPoints() * 96.0 / 72.0;
        }
        startY += anchor.getDy1() / (double) Units.EMU_PER_PIXEL;
        double endY = 0;
        for (int r = 0; r < anchor.getRow2(); r++) {
            endY += sheet.getRow(r).getHeightInPoints() * 96.0 / 72.0;
        }
        endY += anchor.getDy2() / (double) Units.EMU_PER_PIXEL;
        double logoHeightPx = endY - startY;

        assertTrue(Math.abs(logoWidthPx - 407.6) < 4.0, "El ancho del logo debe mantenerse (~408px), fue: " + logoWidthPx);
        assertTrue(Math.abs(logoHeightPx - 108.0) < 2.0, "El alto del logo debe mantenerse (~108px), fue: " + logoHeightPx);

        // 2. Verificar cabecera de tabla con relleno #33CCFF, centrada, borde superior MEDIUM negro y resto THIN negro
        Row headerRow = sheet.getRow(headerRowIdx);
        assertTrue(headerRow.getHeightInPoints() >= 26.0f, "La cabecera debe tener altura cómoda >= 26pt");
        CellStyle headerStyle = headerRow.getCell(0).getCellStyle();
        verificarRellenoCelesteYBordeNegro(headerStyle, BorderStyle.MEDIUM);
        assertEquals(BorderStyle.THIN, headerStyle.getBorderBottom());
        assertEquals(HorizontalAlignment.CENTER, headerStyle.getAlignment());
        assertEquals(VerticalAlignment.CENTER, headerStyle.getVerticalAlignment());

        // 3. Verificar todas las celdas de la fila de datos centradas, sin relleno gris y con bordes finos negros
        Row dataRow = sheet.getRow(dataRowIdx);
        assertTrue(dataRow.getHeightInPoints() >= 22.0f, "Las filas de datos deben tener altura cómoda >= 22pt");
        for (Cell cell : dataRow) {
            CellStyle dataStyle = cell.getCellStyle();
            assertEquals(FillPatternType.NO_FILL, dataStyle.getFillPattern(), "Los datos deben ir sobre fondo blanco");
            assertEquals(HorizontalAlignment.CENTER, dataStyle.getAlignment(), "Todo texto y dato debe ir centrado");
            assertEquals(VerticalAlignment.CENTER, dataStyle.getVerticalAlignment(), "Todo dato debe centrarse verticalmente");
            assertEquals(BorderStyle.THIN, dataStyle.getBorderTop());
            assertEquals(IndexedColors.BLACK.getIndex(), dataStyle.getTopBorderColor());
            assertEquals(IndexedColors.BLACK.getIndex(), dataStyle.getBottomBorderColor());
            assertEquals(IndexedColors.BLACK.getIndex(), dataStyle.getLeftBorderColor());
            assertEquals(IndexedColors.BLACK.getIndex(), dataStyle.getRightBorderColor());
        }

        // 4. Si tiene fila total, verificar etiqueta #33CCFF y cifra en blanco con bordes MEDIUM negros
        if (totalRowIdx != null) {
            Row totalRow = sheet.getRow(totalRowIdx);
            assertTrue(totalRow.getHeightInPoints() >= 24.0f, "La fila total debe tener altura >= 24pt");
            verificarRellenoCelesteYBordeNegro(totalRow.getCell(0).getCellStyle(), BorderStyle.MEDIUM);
            verificarRellenoCelesteYBordeNegro(totalRow.getCell(totalLabelLastCol).getCellStyle(), BorderStyle.MEDIUM);
            CellStyle valStyle = totalRow.getCell(totalValCol).getCellStyle();
            assertEquals(FillPatternType.NO_FILL, valStyle.getFillPattern(), "La cifra total debe quedar en blanco");
            assertEquals(HorizontalAlignment.CENTER, valStyle.getAlignment());
            assertEquals(BorderStyle.MEDIUM, valStyle.getBorderTop());
            assertEquals(BorderStyle.MEDIUM, valStyle.getBorderBottom());
            assertEquals(IndexedColors.BLACK.getIndex(), valStyle.getBottomBorderColor());
        }
    }

    @Test
    public void testExportarConstanciaCarnetsFormatoOficial() throws Exception {
        ExcelExportService service = new ExcelExportService();
        List<ConstanciaCarnetItem> items = List.of(
                new ConstanciaCarnetItem(1, "1001", "LOPEZ", "GARCIA", "ANA MARIA", "0001000001 001 10001"),
                new ConstanciaCarnetItem(2, "1002", "MENDEZ", null, "SOFIA", "0001000002 001 10002")
        );
        File destino = tempDir.resolve("constancia_test.xlsx").toFile();

        service.exportarConstanciaCarnets(items, "OCTUBRE", 2026, "011", destino);
        assertTrue(destino.exists() && destino.length() > 0);

        try (XSSFWorkbook wb = new XSSFWorkbook(new FileInputStream(destino))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            // Filas 0..7 espacio del logo; filas 8..11 encabezado oficial centrado
            assertEquals("UNIDAD DE ACTUALIZACIÓN DE DATOS", sheet.getRow(8).getCell(0).getStringCellValue());
            assertEquals("CONSTANCIA DE ENTREGA DE CARNÉ BAJO RENGLÓN 011", sheet.getRow(9).getCell(0).getStringCellValue());
            assertEquals("OCTUBRE DE 2026", sheet.getRow(10).getCell(0).getStringCellValue());
            assertTrue(sheet.getRow(11).getCell(0).getStringCellValue().startsWith("FECHA DE ENVIO A LA UNIDAD DE ARCHIVO "));

            Row headers = sheet.getRow(13);
            assertEquals("No.", headers.getCell(0).getStringCellValue());
            assertEquals("ID", headers.getCell(1).getStringCellValue());
            assertEquals("APELLIDO 1", headers.getCell(2).getStringCellValue());
            assertEquals("APELLIDO 2", headers.getCell(3).getStringCellValue());
            assertEquals("NOMBRES", headers.getCell(4).getStringCellValue());
            assertEquals("TARJETA", headers.getCell(5).getStringCellValue());

            // Ceros a la izquierda preservados como STRING
            Row row1 = sheet.getRow(14);
            assertEquals(CellType.STRING, row1.getCell(5).getCellType());
            assertEquals("0001000001 001 10001", row1.getCell(5).getStringCellValue());

            // Fila 16 separadora vacía con bordes; Fila 17 total
            Row totalRow = sheet.getRow(17);
            assertEquals("TOTAL DE CONSTANCIAS  REMITIDAS A LA UNIDAD DE ARCHIVO", totalRow.getCell(0).getStringCellValue());
            assertEquals(2.0, totalRow.getCell(5).getNumericCellValue());
            assertEquals(BorderStyle.MEDIUM, totalRow.getCell(5).getCellStyle().getBorderBottom());
            assertEquals(IndexedColors.BLACK.getIndex(), totalRow.getCell(5).getCellStyle().getBottomBorderColor());

            assertNotNull(sheet.getRepeatingRows());
            verificarPlantillaOficial(sheet, 13, 14, 17, 4, 5);
        }
    }

    @Test
    public void testExportarInventarioMensualFormatoOficial() throws Exception {
        ExcelExportService service = new ExcelExportService();
        List<InventarioMensualItem> items = List.of(
                new InventarioMensualItem(1, "PVC-01", "Tarjeta PVC Blanca", 100, 50, 20, 130)
        );
        File destino = tempDir.resolve("inventario_test.xlsx").toFile();

        service.exportarInventarioMensual(items, "NOVIEMBRE", 2026, destino);
        assertTrue(destino.exists() && destino.length() > 0);

        try (XSSFWorkbook wb = new XSSFWorkbook(new FileInputStream(destino))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            assertEquals("UNIDAD DE ACTUALIZACIÓN DE DATOS", sheet.getRow(8).getCell(0).getStringCellValue());
            assertEquals("INFORME INVENTARIO RRHH", sheet.getRow(9).getCell(0).getStringCellValue());
            assertEquals("NOVIEMBRE DE 2026", sheet.getRow(10).getCell(0).getStringCellValue());
            assertTrue(sheet.getRow(11).getCell(0).getStringCellValue().startsWith("FECHA DE ENVIO A LA UNIDAD DE ARCHIVO "));
            assertEquals("Saldo Final", sheet.getRow(13).getCell(6).getStringCellValue());
            assertEquals(130.0, sheet.getRow(14).getCell(6).getNumericCellValue());
            verificarPlantillaOficial(sheet, 13, 14, 16, 5, 6);
        }
    }

    @Test
    public void testExportarVisitasConNombresSeparados() throws Exception {
        ExcelExportService service = new ExcelExportService();
        List<VisitaResumen> items = List.of(
                new VisitaResumen(10, LocalDateTime.of(2026, 11, 24, 9, 30), "1003", "011",
                        "CARLOS", "EDUARDO", "PEREZ", "MORALES",
                        "Departamento RRHH", "5555-0000", "Gustavo Barillas", true,
                        "0001000003 001 10003")
        );
        File destino = tempDir.resolve("visitas_test.xlsx").toFile();

        service.exportarVisitas(items, "DEL 01/11/2026 AL 24/11/2026", destino);
        assertTrue(destino.exists());

        try (XSSFWorkbook wb = new XSSFWorkbook(new FileInputStream(destino))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            Row headers = sheet.getRow(13);
            assertEquals("PRIMER APELLIDO", headers.getCell(3).getStringCellValue());
            assertEquals("SEGUNDO APELLIDO", headers.getCell(4).getStringCellValue());
            assertEquals("PRIMER NOMBRE", headers.getCell(5).getStringCellValue());
            assertEquals("SEGUNDO NOMBRE", headers.getCell(6).getStringCellValue());
            assertEquals("TARJETA ENTREGADA", headers.getCell(7).getStringCellValue());

            Row r = sheet.getRow(14);
            assertEquals("PEREZ", r.getCell(3).getStringCellValue());
            assertEquals("MORALES", r.getCell(4).getStringCellValue());
            assertEquals("CARLOS", r.getCell(5).getStringCellValue());
            assertEquals("EDUARDO", r.getCell(6).getStringCellValue());
            assertEquals("0001000003 001 10003", r.getCell(7).getStringCellValue());
            verificarPlantillaOficial(sheet, 13, 14, 16, 10, 11);
        }
    }

    @Test
    public void testExportarReportesBienesYAusencias() throws Exception {
        ExcelExportService service = new ExcelExportService();

        ReporteDetalladoItem rep = new ReporteDetalladoItem(
                1, "MENSUAL", "Cierre Noviembre",
                "Descripción extensa de prueba para validar que el ajuste automático de ancho y alto envuelve múltiples líneas sin cortar ningún carácter del texto exportado en el expediente completo aun cuando supera doscientos veinte caracteres seguidos de texto continuo.",
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
                "APROBADO", LocalDateTime.now(), "gbarillas", "Gustavo Efrain Barillas Porras", 2
        );
        List<HistorialEstadoItem> hist = List.of(
                new HistorialEstadoItem(1, 1, null, "PENDIENTE",
                        "Comentario suficientemente largo para validar el ajuste automático de altura de fila en historial de auditoría",
                        LocalDateTime.now(), "gbarillas", "DESARROLLADOR", "Gustavo Efrain Barillas Porras")
        );
        List<BienItem> bienes = List.of(
                new BienItem("DEMO-0001", "Escritorio", "Escritorio modular ejecutivo de madera", "S/S",
                        new BigDecimal("1500.50"), "ENCONTRADO", "BUEN_ESTADO", LocalDateTime.now(), "", null)
        );
        List<SolicitudAusenciaItem> ausencias = List.of(
                new SolicitudAusenciaItem(1, 2, "Gustavo Efrain Barillas Porras", "VACACIONES",
                        LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 4,
                        "Descanso programado con texto suficientemente amplio para verificar centrado y espacio",
                        null, "APROBADA", LocalDateTime.now(), "gbarillas", "Gustavo", null, null, null, null)
        );

        File fBandeja = tempDir.resolve("bandeja.xlsx").toFile();
        File fFicha = tempDir.resolve("ficha.xlsx").toFile();
        File fBienes = tempDir.resolve("bienes.xlsx").toFile();
        File fAusencias = tempDir.resolve("ausencias.xlsx").toFile();

        service.exportarReportes(List.of(rep), fBandeja);
        service.exportarFichaReporte(rep, hist, fFicha);
        service.exportarBienes(bienes, fBienes);
        service.exportarAusencias(ausencias, "TODOS", fAusencias);

        try (XSSFWorkbook wb = new XSSFWorkbook(new FileInputStream(fBandeja))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            assertTrue(sheet.getColumnWidth(5) >= 9000, "La columna Emisor debe ampliarse para nombres completos");
            verificarPlantillaOficial(sheet, 13, 14, 16, 6, 7);
        }
        try (XSSFWorkbook wb = new XSSFWorkbook(new FileInputStream(fFicha))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            verificarRellenoCelesteYBordeNegro(sheet.getRow(13).getCell(0).getCellStyle(), BorderStyle.THIN);
            assertEquals(HorizontalAlignment.CENTER, sheet.getRow(13).getCell(0).getCellStyle().getAlignment());
            assertTrue(sheet.getRow(20).getHeightInPoints() > 24.0f, "La fila de descripción larga debe expandir su alto");
            assertTrue(sheet.getRow(24).getHeightInPoints() > 24.0f, "La fila de comentario largo debe expandir su alto");
            verificarPlantillaOficial(sheet, 23, 24, null, -1, -1);
        }
        try (XSSFWorkbook wb = new XSSFWorkbook(new FileInputStream(fBienes))) {
            verificarPlantillaOficial(wb.getSheetAt(0), 13, 14, 16, 3, 4);
        }
        try (XSSFWorkbook wb = new XSSFWorkbook(new FileInputStream(fAusencias))) {
            verificarPlantillaOficial(wb.getSheetAt(0), 13, 14, 16, 6, 7);
        }
    }

    @Test
    public void testFormulaInjectionSeEscapaComoTexto() throws Exception {
        ExcelExportService service = new ExcelExportService();
        List<ConstanciaCarnetItem> items = List.of(
                new ConstanciaCarnetItem(1, "=cmd|' /C calc'!A0", "LOPEZ", "GARCIA",
                        "ANA MARIA", "0001000001 001 10001")
        );
        File destino = tempDir.resolve("formula_test.xlsx").toFile();
        service.exportarConstanciaCarnets(items, "OCTUBRE", 2026, "011", destino);

        try (XSSFWorkbook wb = new XSSFWorkbook(new FileInputStream(destino))) {
            Cell id = wb.getSheetAt(0).getRow(14).getCell(1);
            assertEquals(CellType.STRING, id.getCellType());
            assertTrue(id.getStringCellValue().startsWith("'="),
                    "El valor debe exportarse como texto, no como formula");
        }
    }

    @Test
    public void testExportarCreaCarpetaDestinoSiNoExiste() throws Exception {
        ExcelExportService service = new ExcelExportService();
        List<ConstanciaCarnetItem> items = List.of(
                new ConstanciaCarnetItem(1, "1001", "LOPEZ", "GARCIA",
                        "ANA MARIA", "0001000001 001 10001")
        );
        File destino = tempDir.resolve("nueva/carpeta/constancia.xlsx").toFile();
        service.exportarConstanciaCarnets(items, "OCTUBRE", 2026, "011", destino);
        assertTrue(destino.exists() && destino.length() > 0);
    }
}
