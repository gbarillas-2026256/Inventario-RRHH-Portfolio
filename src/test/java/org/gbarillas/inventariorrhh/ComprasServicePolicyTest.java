package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.LineaIngresoDraft;
import org.gbarillas.inventariorrhh.model.LineaSolicitudDraft;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.service.ComprasService;
import org.gbarillas.inventariorrhh.service.ComprasService.ValidationException;
import org.junit.jupiter.api.Test;

public class ComprasServicePolicyTest {

    private ComprasService service() {
        return new ComprasService(null);
    }

    @Test
    public void operadorNoPuedeCrearSolicitud() {
        ComprasService service = service();
        UserSession operador = new UserSession(2, "operacion", Role.OPERATOR, 20, "Operador Test");

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.crearSolicitud(
                        operador, null, "Proveedor X", null, false,
                        List.of(new LineaSolicitudDraft("MAT-1", "Material", 1, null))));

        assertTrue(ex.getMessage().contains("ENCARGADO") || ex.getMessage().contains("DESARROLLADOR"),
                "El operador no debe poder crear solicitudes: " + ex.getMessage());
    }

    @Test
    public void sesionNulaNoPuedeCrearSolicitud() {
        ComprasService service = service();

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.crearSolicitud(null, null, "Proveedor X", null, false, List.of()));

        assertTrue(ex.getMessage().contains("sesion") || ex.getMessage().contains("sesión"),
                "Debe validar la sesion antes de crear la solicitud: " + ex.getMessage());
    }

    @Test
    public void jsonDeSolicitudNoFuerzaSolicitadoYMantieneLineas() {
        String json = ComprasService.serializarLineasSolicitud(
                List.of(new LineaSolicitudDraft("MAT-1", "Material", 3, "Tucan")));
        assertTrue(json.contains("\"id_material\":\"MAT-1\""));
        assertTrue(json.contains("\"cantidad\":3"));
        assertFalse(json.contains("solicitado"));
    }
}
