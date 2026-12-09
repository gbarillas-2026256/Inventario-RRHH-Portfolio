package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Properties;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.security.PasswordHasher;
import org.gbarillas.inventariorrhh.service.UserService;
import org.gbarillas.inventariorrhh.service.UserService.ValidationException;
import org.junit.jupiter.api.Test;

public class UserServicePolicyTest {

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
    public void testPoliticaLongitudMinima12YMax72Bytes() {
        assertEquals(12, UserService.MIN_PASSWORD_LENGTH);

        assertThrows(ValidationException.class, () -> UserService.validarPoliticaContrasena(null));
        assertThrows(ValidationException.class, () -> UserService.validarPoliticaContrasena("            "));
        assertThrows(ValidationException.class, () -> UserService.validarPoliticaContrasena("corta_11chr"));
        assertThrows(ValidationException.class, () -> UserService.validarPoliticaContrasena("a".repeat(73)));

        assertDoesNotThrow(() -> UserService.validarPoliticaContrasena("ClaveSegura#2026"));
        assertDoesNotThrow(() -> UserService.validarPoliticaContrasena("frase larga con espacios"));
    }

    @Test
    public void testActualizarUsuarioValidaClaveAntesDeIrAMysql() {
        UserService service = new UserService(dummyDb(), new PasswordHasher());
        UserSession admin = new UserSession(1, "admin", Role.DEVELOPER, 1, "Admin");

        // Debe fallar por ValidationException (política de contraseña) antes de intentar abrir conexión JDBC
        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.actualizarUsuario(admin, 5, "lucy.morales", Role.OPERATOR, "corta123"));
        assertTrue(ex.getMessage().contains("12"));
    }

    @Test
    public void testPasswordHasherCosto12YVerifyNuloSeguro() {
        PasswordHasher hasher = new PasswordHasher();
        String hash = hasher.hash("ClaveDePrueba#2026");
        assertTrue(hash.matches("\\$2[ab]\\$12\\$[./A-Za-z0-9]{53}"));
        assertTrue(hasher.verify("ClaveDePrueba#2026", hash));
        assertEquals(false, hasher.verify("otra", hash));
        assertEquals(false, hasher.verify(null, hash));
        assertEquals(false, hasher.verify("ClaveDePrueba#2026", null));
    }

    @Test
    public void testEliminarUsuarioNoSePuedeEliminarLaPropiaCuenta() {
        UserService service = new UserService(dummyDb(), new PasswordHasher());
        UserSession admin = new UserSession(1, "admin", Role.DEVELOPER, 1, "Admin");

        ValidationException ex = assertThrows(ValidationException.class, () -> service.eliminarUsuario(admin, admin.getIdUser()));
        assertTrue(ex.getMessage().contains("propia"));
    }

    @Test
    public void testEliminarUsuarioOperadorSinPermiso() {
        UserService service = new UserService(dummyDb(), new PasswordHasher());
        UserSession operador = new UserSession(2, "op1", Role.OPERATOR, 2, "Operador Uno");

        ValidationException ex = assertThrows(ValidationException.class, () -> service.eliminarUsuario(operador, 5));
        assertTrue(ex.getMessage().contains("Acceso denegado"));
    }
}
