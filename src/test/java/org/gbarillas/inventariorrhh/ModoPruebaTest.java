package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Properties;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.security.PasswordHasher;
import org.gbarillas.inventariorrhh.service.LoginService;
import org.gbarillas.inventariorrhh.service.UserService;
import org.gbarillas.inventariorrhh.service.UserService.ValidationException;
import org.gbarillas.inventariorrhh.util.DatosPrueba;
import org.junit.jupiter.api.Test;

/**
 * Pruebas del modo de prueba publico: deteccion de cuentas Tester,
 * enmascarado central y bloqueos de seguridad en UserService.
 */
public class ModoPruebaTest {

    private Db dummyDb() {
        Properties p = new Properties();
        p.setProperty("db.host", "127.0.0.1");
        p.setProperty("db.port", "1");
        p.setProperty("db.name", "dummy");
        p.setProperty("db.user", "dummy");
        p.setProperty("db.password", "dummy");
        return new Db(AppConfig.fromProperties(p));
    }

    private UserSession sesionEnmascarada() {
        return new UserSession(5, "Tester_TxT", Role.DEVELOPER, 5, "Tester de Prueba RRHH", true);
    }

    private UserSession sesionNormal() {
        return new UserSession(1, "lucy.morales", Role.DEVELOPER, 1, "Lucy Morales", false);
    }

    @Test
    public void testDetectaCuentasTesterSinDistinguirMayusculas() {
        assertTrue(LoginService.esCuentaDePrueba("Tester_TxT"));
        assertTrue(LoginService.esCuentaDePrueba("  tester.demo  "));
        assertTrue(LoginService.esCuentaDePrueba("TESTER"));
        assertFalse(LoginService.esCuentaDePrueba("lucy.morales"));
        assertFalse(LoginService.esCuentaDePrueba("miTester"));
        assertFalse(LoginService.esCuentaDePrueba(null));
        assertFalse(LoginService.esCuentaDePrueba("   "));
    }

    @Test
    public void testEnmascaraTextoNumeroYMoneda() {
        UserSession prueba = sesionEnmascarada();
        UserSession normal = sesionNormal();

        assertEquals("****", DatosPrueba.texto("Bien #123", prueba));
        assertEquals("****", DatosPrueba.numero(42, prueba));
        assertEquals("Q ****", DatosPrueba.moneda(new BigDecimal("1500.00"), prueba));
        assertEquals(" · MODO DE PRUEBA", DatosPrueba.sufijoModoPrueba(prueba));

        assertEquals("Bien #123", DatosPrueba.texto("Bien #123", normal));
        assertEquals("42", DatosPrueba.numero(42, normal));
        assertEquals("Q 1500.00", DatosPrueba.moneda(new BigDecimal("1500.00"), normal));
        assertEquals("", DatosPrueba.sufijoModoPrueba(normal));
        assertEquals("—", DatosPrueba.texto(null, normal));
        assertEquals("—", DatosPrueba.numero(null, normal));
    }

    @Test
    public void testListasVaciasParaSesionEnmascarada() {
        List<String> datos = List.of("a", "b");
        assertTrue(DatosPrueba.vaciar(datos, sesionEnmascarada()).isEmpty());
        assertEquals(datos, DatosPrueba.vaciar(datos, sesionNormal()));
        assertTrue(DatosPrueba.vaciar(null, sesionNormal()).isEmpty());
        assertFalse(DatosPrueba.ocultar(sesionNormal()));
        assertTrue(DatosPrueba.ocultar(sesionEnmascarada()));
        assertFalse(DatosPrueba.ocultar(null));
    }

    @Test
    public void testListadosDeUsuariosNoConsultadosEnModoPrueba() throws Exception {
        UserService service = new UserService(dummyDb(), new PasswordHasher());

        // El dummyDb apunta a un puerto cerrado: si intentara consultar, fallaria.
        assertTrue(service.listarUsuarios(sesionEnmascarada()).isEmpty());
        assertTrue(service.listarTodoPersonalAtencion(sesionEnmascarada()).isEmpty());
    }

    @Test
    public void testModoPruebaSoloPermiteCrearUsuariosTester() {
        UserService service = new UserService(dummyDb(), new PasswordHasher());
        UserSession prueba = sesionEnmascarada();

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.crearUsuario(prueba, "Operador Demo", "operador.demo", "ClaveSegura#2026", Role.OPERATOR));
        assertTrue(ex.getMessage().contains("Tester"));

        ValidationException exUpdate = assertThrows(ValidationException.class, () ->
                service.actualizarUsuario(prueba, 9, "otro.usuario", Role.OPERATOR, null));
        assertTrue(exUpdate.getMessage().contains("Tester"));
    }
}
