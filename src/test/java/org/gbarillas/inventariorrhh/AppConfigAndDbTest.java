package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class AppConfigAndDbTest {

    @TempDir
    Path tempDir;

    private Properties baseProps() {
        Properties p = new Properties();
        p.setProperty("db.host", "192.168.1.50");
        p.setProperty("db.port", "3306");
        p.setProperty("db.name", "inventario_recursos_humanos_in4av");
        p.setProperty("db.user", "inventario_operacion");
        p.setProperty("db.password", "clave-de-prueba-segura");
        return p;
    }

    @Test
    public void testDefaultsSegurosYPropiedadesDb() {
        AppConfig cfg = AppConfig.fromProperties(baseProps());
        assertEquals("VERIFY_CA", cfg.getSslMode());
        assertEquals(5000, cfg.getConnectTimeoutMs());
        assertEquals(30000, cfg.getSocketTimeoutMs());

        Db db = new Db(cfg);
        assertEquals("jdbc:mysql://192.168.1.50:3306/inventario_recursos_humanos_in4av", db.buildJdbcUrl());

        Properties jdbc = db.buildConnectionProperties();
        assertEquals("true", jdbc.getProperty("noAccessToProcedureBodies"));
        assertEquals("5000", jdbc.getProperty("connectTimeout"));
        assertEquals("30000", jdbc.getProperty("socketTimeout"));
        assertEquals("VERIFY_CA", jdbc.getProperty("sslMode"));
        assertFalse(jdbc.containsKey("autoReconnect"), "No debe incluir autoReconnect");
    }

    @Test
    public void testCargaDesdeArchivoConOverrides() throws Exception {
        Path file = tempDir.resolve("app.properties");
        Files.writeString(file, """
                db.host=localhost
                db.port=3307
                db.name=inventario_rrhh_prueba
                db.user=operador
                db.password=secreto
                db.sslMode=required
                db.connectTimeout=7000
                db.socketTimeout=45000
                """);

        AppConfig cfg = AppConfig.load(file);
        assertEquals("REQUIRED", cfg.getSslMode());
        assertEquals(7000, cfg.getConnectTimeoutMs());
        assertEquals(45000, cfg.getSocketTimeoutMs());
        assertEquals(3307, cfg.getPort());
    }

    @Test
    public void testRechazaSslDisabledYValoresInvalidos() {
        Properties disabled = baseProps();
        disabled.setProperty("db.sslMode", "DISABLED");
        assertThrows(IllegalStateException.class, () -> AppConfig.fromProperties(disabled));

        Properties badPort = baseProps();
        badPort.setProperty("db.port", "99999");
        assertThrows(IllegalStateException.class, () -> AppConfig.fromProperties(badPort));

        Properties badTimeout = baseProps();
        badTimeout.setProperty("db.connectTimeout", "0");
        assertThrows(IllegalStateException.class, () -> AppConfig.fromProperties(badTimeout));

        Properties missingPass = baseProps();
        missingPass.remove("db.password");
        assertThrows(IllegalStateException.class, () -> AppConfig.fromProperties(missingPass));

        assertTrue(assertThrows(IllegalStateException.class,
                () -> AppConfig.load(tempDir.resolve("inexistente.properties"))).getMessage().contains("inexistente"));
    }

    @Test
    public void testTruststorePropioSeTraduceAPropiedadesDeConnectorJ() throws Exception {
        Path ts = Files.createFile(tempDir.resolve("truststore.p12"));
        Properties p = baseProps();
        p.setProperty("db.trustStore", ts.toString());
        p.setProperty("db.trustStorePassword", "otra-clave");

        Properties jdbc = new Db(AppConfig.fromProperties(p)).buildConnectionProperties();
        assertEquals(ts.toUri().toString(), jdbc.getProperty("trustCertificateKeyStoreUrl"));
        assertEquals("PKCS12", jdbc.getProperty("trustCertificateKeyStoreType"));
        assertEquals("otra-clave", jdbc.getProperty("trustCertificateKeyStorePassword"));
    }

    @Test
    public void testSinTruststoreNoAgregaPropiedadesYRechazaArchivoInexistente() {
        Properties jdbc = new Db(AppConfig.fromProperties(baseProps())).buildConnectionProperties();
        assertFalse(jdbc.containsKey("trustCertificateKeyStoreUrl"));
        assertFalse(jdbc.containsKey("trustCertificateKeyStorePassword"));

        Properties p = baseProps();
        p.setProperty("db.trustStore", tempDir.resolve("no-existe.p12").toString());
        assertTrue(assertThrows(IllegalStateException.class, () -> AppConfig.fromProperties(p))
                .getMessage().contains("no-existe.p12"));
    }
}
