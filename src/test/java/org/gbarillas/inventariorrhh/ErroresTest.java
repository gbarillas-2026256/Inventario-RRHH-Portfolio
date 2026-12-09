package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.sql.SQLTimeoutException;
import org.gbarillas.inventariorrhh.util.Errores;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ErroresTest {

    @TempDir
    Path tempDir;

    @Test
    public void testTraduceErroresSqlDeFormaAmigable() {
        SQLException negocio = new SQLException("Stock insuficiente para el material", "45000", 1644);
        assertEquals("Stock insuficiente para el material", Errores.mensajeAmigable(negocio));

        SQLException timeout = new SQLTimeoutException("Read timed out", "08S01");
        assertTrue(Errores.mensajeAmigable(timeout).toLowerCase().contains("tiempo de espera"));

        SQLException permiso = new SQLException("execute command denied to user 'inventario_operacion'", "42000", 1370);
        String msgPermiso = Errores.mensajeAmigable(permiso);
        assertTrue(msgPermiso.toLowerCase().contains("permisos"));
        assertFalse(msgPermiso.contains("execute command denied"));

        SQLException pkix = new SQLException("PKIX path building failed: unable to find valid certification path", "08S01", 0);
        assertTrue(Errores.mensajeAmigable(pkix).toLowerCase().contains("certificado tls"));
    }

    @Test
    public void testRegistraDetalleEnArchivoLog() throws Exception {
        Path logFile = tempDir.resolve("errores.log");
        Errores.registrar(logFile, "Prueba de registro", new SQLException("Fallo simulado", "45000", 1644));

        assertTrue(Files.exists(logFile));
        String contenido = Files.readString(logFile);
        assertTrue(contenido.contains("Prueba de registro"));
        assertTrue(contenido.contains("SQLState: 45000"));
        assertTrue(contenido.contains("Fallo simulado"));
    }
}
