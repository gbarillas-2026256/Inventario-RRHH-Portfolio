package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Properties;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.service.InventarioService;
import org.gbarillas.inventariorrhh.service.InventarioService.ValidationException;
import org.junit.jupiter.api.Test;

public class InventarioServicePolicyTest {

    private Db dummyDb() {
        Properties p = new Properties();
        p.setProperty("db.host", "127.0.0.1");
        p.setProperty("db.port", "1");
        p.setProperty("db.name", "dummy");
        p.setProperty("db.user", "dummy");
        p.setProperty("db.password", "dummy");
        return new Db(AppConfig.fromProperties(p));
    }

    @Test
    public void cuentaSinPersonaNoPuedeCambiarEstadoMaterial() {
        InventarioService service = new InventarioService(dummyDb());
        UserSession managerSinPersona = new UserSession(1, "admin", Role.MANAGER, null, "Admin");

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.cambiarEstadoMaterial(managerSinPersona, "MAT-1", false));

        assertTrue(ex.getMessage().contains("persona"),
                "El mensaje debe explicar que la cuenta no tiene persona asociada");
    }

    @Test
    public void sesionNulaNoPuedeCambiarEstadoMaterial() {
        InventarioService service = new InventarioService(dummyDb());

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.cambiarEstadoMaterial(null, "MAT-1", false));

        assertTrue(ex.getMessage().contains("sesi"));
    }

    @Test
    public void sesionNulaNoPuedeEliminarMaterial() {
        InventarioService service = new InventarioService(dummyDb());

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.eliminarMaterial(null, "MAT-1"));

        assertTrue(ex.getMessage().contains("sesi"));
    }

    @Test
    public void cuentaSinPersonaNoPuedeEliminarMaterial() {
        InventarioService service = new InventarioService(dummyDb());
        UserSession managerSinPersona = new UserSession(1, "admin", Role.MANAGER, null, "Admin");

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.eliminarMaterial(managerSinPersona, "MAT-1"));

        assertTrue(ex.getMessage().contains("persona"));
    }

    @Test
    public void operadorNoPuedeEliminarMaterial() {
        InventarioService service = new InventarioService(dummyDb());
        UserSession operador = new UserSession(1, "operador", Role.OPERATOR, 1, "Operador");

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.eliminarMaterial(operador, "MAT-1"));

        assertTrue(ex.getMessage().contains("Acceso denegado"));
    }

    @Test
    public void codigoVacioNoPuedeEliminarMaterial() {
        InventarioService service = new InventarioService(dummyDb());
        UserSession manager = new UserSession(1, "admin", Role.MANAGER, 1, "Admin");

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.eliminarMaterial(manager, " "));

        assertTrue(ex.getMessage().contains("material"));
    }

    @Test
    public void sesionNulaNoPuedeEliminarHistorialMaterial() {
        InventarioService service = new InventarioService(dummyDb());

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.eliminarHistorialMaterial(null, "MAT-1"));

        assertTrue(ex.getMessage().contains("sesi"));
    }

    @Test
    public void cuentaSinPersonaNoPuedeEliminarHistorialMaterial() {
        InventarioService service = new InventarioService(dummyDb());
        UserSession managerSinPersona = new UserSession(1, "admin", Role.MANAGER, null, "Admin");

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.eliminarHistorialMaterial(managerSinPersona, "MAT-1"));

        assertTrue(ex.getMessage().contains("persona"));
    }

    @Test
    public void operadorNoPuedeEliminarHistorialMaterial() {
        InventarioService service = new InventarioService(dummyDb());
        UserSession operador = new UserSession(1, "operador", Role.OPERATOR, 1, "Operador");

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.eliminarHistorialMaterial(operador, "MAT-1"));

        assertTrue(ex.getMessage().contains("Acceso denegado"));
    }

    @Test
    public void codigoVacioNoPuedeEliminarHistorialMaterial() {
        InventarioService service = new InventarioService(dummyDb());
        UserSession manager = new UserSession(1, "admin", Role.MANAGER, 1, "Admin");

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.eliminarHistorialMaterial(manager, " "));

        assertTrue(ex.getMessage().contains("material"));
    }

    @Test
    public void operadorNoPuedeListarNotificaciones() {
        InventarioService service = new InventarioService(dummyDb());
        UserSession operador = new UserSession(1, "operador", Role.OPERATOR, 1, "Operador");

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.listarNotificaciones(operador));

        assertTrue(ex.getMessage().contains("Acceso denegado"));
    }

    @Test
    public void sesionNulaNoPuedeListarNotificaciones() {
        InventarioService service = new InventarioService(dummyDb());

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.listarNotificaciones(null));

        assertTrue(ex.getMessage().contains("sesi"));
    }

    @Test
    public void notificacionInvalidaNoSePuedeMarcarLeida() {
        InventarioService service = new InventarioService(dummyDb());
        UserSession manager = new UserSession(1, "admin", Role.MANAGER, 1, "Admin");

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.marcarNotificacionLeida(manager, 0));

        assertTrue(ex.getMessage().contains("notificación"));
    }

    @Test
    public void sesionNulaNoPuedeEliminarNotificacion() {
        InventarioService service = new InventarioService(dummyDb());

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.eliminarNotificacion(null, 1));

        assertTrue(ex.getMessage().contains("sesi"));
    }
}
