package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.DetalleVisitaItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.TipoMovimiento;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.service.VisitaService;
import org.gbarillas.inventariorrhh.service.VisitaService.ValidationException;
import org.junit.jupiter.api.Test;

public class VisitaServiceValidationTest {

    private VisitaService newService() {
        Properties p = new Properties();
        p.setProperty("db.host", "127.0.0.1");
        p.setProperty("db.port", "1");
        p.setProperty("db.name", "dummy");
        p.setProperty("db.user", "dummy");
        p.setProperty("db.password", "dummy");
        return new VisitaService(new Db(AppConfig.fromProperties(p)));
    }

    @Test
    public void testJsonEscapaTodosLosCaracteresDeControl() {
        DetalleVisitaItem item = new DetalleVisitaItem(
                "MAT-01",
                "Lapicero",
                "Consumible",
                "Entrega",
                TipoMovimiento.ENTREGA,
                2,
                false,
                null,
                null,
                null,
                null,
                "Linea\tcon \"comillas\", \\barra\ny\u0007control\r\b\f_fin"
        );
        String json = VisitaService.serializarLineasAJson(List.of(item));
        assertTrue(json.contains("\\t"));
        assertTrue(json.contains("\\\"comillas\\\""));
        assertTrue(json.contains("\\\\barra"));
        assertTrue(json.contains("\\n"));
        assertTrue(json.contains("\\u0007"));
        assertTrue(json.contains("\\r"));
        assertTrue(json.contains("\\b"));
        assertTrue(json.contains("\\f"));
        assertFalse(json.contains("\u0007"));
    }

    @Test
    public void testSerializaVariasLineasConImpresorasDistintas() {
        DetalleVisitaItem carnetA = new DetalleVisitaItem(
                "CARNET-V42", "Carnet PVC", "Carné", "Nuevo (Primer carné)",
                TipoMovimiento.ENTREGA, 1, true, "CARNET-A", 7, "Impresora A", null, null);
        DetalleVisitaItem consumible = new DetalleVisitaItem(
                "MAT-01", "Lapicero", "Consumible", "Entrega",
                TipoMovimiento.ENTREGA, 2, false, null, null, null, null, null);
        DetalleVisitaItem carnetB = new DetalleVisitaItem(
                "CARNET-V42", "Carnet PVC", "Carné", "Nuevo (Primer carné)",
                TipoMovimiento.ENTREGA, 1, true, "CARNET-B", 8, "Impresora B", null, null);

        String json = VisitaService.serializarLineasAJson(List.of(carnetA, consumible, carnetB));

        assertEquals(3, contarOcurrencias(json, "\"id_material\":"));
        assertTrue(json.contains("\"codigo_carnet\":\"CARNET-A\""));
        assertTrue(json.contains("\"codigo_carnet\":\"CARNET-B\""));
        assertTrue(json.contains("\"id_persona_impresion\":7"));
        assertTrue(json.contains("\"id_persona_impresion\":8"));
        assertTrue(json.contains("\"id_persona_impresion\":null"));
    }

    private static int contarOcurrencias(String texto, String buscado) {
        int contador = 0;
        int desde = 0;
        while ((desde = texto.indexOf(buscado, desde)) >= 0) {
            contador++;
            desde += buscado.length();
        }
        return contador;
    }

    @Test
    public void testRegistrarVisitaValidaUuidYLongitudesAntesDeSql() {
        VisitaService service = newService();
        UserSession session = new UserSession(2, "lucy", Role.OPERATOR, 2, "Lucy");
        List<DetalleVisitaItem> lineas = List.of(new DetalleVisitaItem(
                "MAT-01", "Lapicero", "Consumible", "Entrega",
                TipoMovimiento.ENTREGA, 1, false, null, null, null, null, null));

        assertThrows(ValidationException.class, () ->
                service.registrarVisita(session, "no-es-uuid", "11012", "011",
                        "Juan", null, "Perez", null, "RRHH", null, lineas));

        assertThrows(ValidationException.class, () ->
                service.registrarVisita(session, UUID.randomUUID().toString(), "1".repeat(21), "011",
                        "Juan", null, "Perez", null, "RRHH", null, lineas));

        assertThrows(ValidationException.class, () ->
                service.registrarVisita(session, UUID.randomUUID().toString(), "11012", "011",
                        "A".repeat(61), null, "Perez", null, "RRHH", null, lineas));

        List<DetalleVisitaItem> obsLarga = List.of(new DetalleVisitaItem(
                "MAT-01", "Lapicero", "Consumible", "Entrega",
                TipoMovimiento.ENTREGA, 1, false, null, null, null, null, "x".repeat(256)));
        assertThrows(ValidationException.class, () ->
                service.registrarVisita(session, UUID.randomUUID().toString(), "11012", "011",
                        "Juan", null, "Perez", null, "RRHH", null, obsLarga));
    }

    @Test
    public void testAdjuntarComprobanteRechazaMagicBytesFalsosOMimeDistinto() {
        VisitaService service = newService();
        UserSession session = new UserSession(2, "lucy", Role.OPERATOR, 2, "Lucy");

        byte[] falsoEjecutable = "MZ-no-es-imagen".getBytes(StandardCharsets.UTF_8);
        assertThrows(ValidationException.class, () ->
                service.adjuntarComprobante(session, 1, "firma.jpg", falsoEjecutable));

        byte[] pngReal = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00};
        assertThrows(ValidationException.class, () ->
                service.adjuntarComprobante(session, 1, "renombrado.jpg", pngReal));
    }
}
