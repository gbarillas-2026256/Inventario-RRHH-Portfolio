package org.gbarillas.inventariorrhh.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fabrica de conexiones JDBC a MySQL con un pool compartido por configuracion.
 *
 * Mantiene las propiedades de conexion seguras (TLS configurable, timeouts,
 * noAccessToProcedureBodies) y reutiliza conexiones para evitar el costo de
 * abrir un socket y negociar TLS en cada consulta.
 */
public final class Db {

    private static final int MAX_POOL_SIZE = 5;
    private static final Map<String, HikariDataSource> POOLS = new ConcurrentHashMap<>();

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            POOLS.values().forEach(HikariDataSource::close);
            POOLS.clear();
        }, "inventario-rrhh-db-shutdown"));
    }

    private final AppConfig config;

    public Db(AppConfig config) {
        this.config = Objects.requireNonNull(config, "La configuracion no puede ser nula");
    }

    public String buildJdbcUrl() {
        return "jdbc:mysql://%s:%d/%s".formatted(
                config.getHost(),
                config.getPort(),
                config.getName()
        );
    }

    public Properties buildConnectionProperties() {
        Properties props = new Properties();
        props.setProperty("user", config.getUser());
        props.setProperty("password", config.getPassword());
        // Permite ejecutar SPs con parametros OUT sin permisos sobre mysql.proc.
        props.setProperty("noAccessToProcedureBodies", "true");
        // Evita que la aplicacion quede colgada indefinidamente ante fallos de red.
        props.setProperty("connectTimeout", String.valueOf(config.getConnectTimeoutMs()));
        props.setProperty("socketTimeout", String.valueOf(config.getSocketTimeoutMs()));
        // Cifrado TLS con verificacion configurable (por defecto VERIFY_CA).
        props.setProperty("sslMode", config.getSslMode());
        // Truststore propio con la CA de MySQL: no exige administrador ni modificar el JDK,
        // y viaja con la app (tambien con jpackage). Sin el, Connector/J usa el cacerts del JDK.
        if (config.getTrustStore() != null) {
            props.setProperty("trustCertificateKeyStoreUrl", config.getTrustStore().toUri().toString());
            props.setProperty("trustCertificateKeyStoreType", "PKCS12");
            props.setProperty("trustCertificateKeyStorePassword", config.getTrustStorePassword());
        }
        return props;
    }

    public Connection getConnection() throws SQLException {
        return dataSource().getConnection();
    }

    private HikariDataSource dataSource() {
        String key = buildJdbcUrl() + "|" + config.getUser() + "|" + config.getSslMode()
                + "|" + Integer.toHexString(config.getPassword().hashCode())
                + "|" + (config.getTrustStore() == null ? "" : config.getTrustStore().toAbsolutePath());
        HikariDataSource existing = POOLS.get(key);
        if (existing != null) {
            return existing;
        }
        synchronized (POOLS) {
            return POOLS.computeIfAbsent(key, ignored -> createDataSource());
        }
    }

    private HikariDataSource createDataSource() {
        HikariConfig hikari = new HikariConfig();
        hikari.setPoolName("inventario-rrhh");
        hikari.setJdbcUrl(buildJdbcUrl());
        hikari.setUsername(config.getUser());
        hikari.setPassword(config.getPassword());

        // Hikari exige un tiempo de conexion de al menos 250 ms y que el de
        // validacion sea menor. Se acota para no romper configuraciones agresivas.
        int connectionTimeout = Math.max(1000, config.getConnectTimeoutMs());
        hikari.setConnectionTimeout(connectionTimeout);
        hikari.setValidationTimeout(Math.max(250, Math.min(3000, connectionTimeout - 1)));
        hikari.setMaximumPoolSize(MAX_POOL_SIZE);
        hikari.setMinimumIdle(1);
        hikari.setIdleTimeout(60_000);
        hikari.setMaxLifetime(1_800_000);
        // No bloquear el arranque de la interfaz si la base no responde.
        hikari.setInitializationFailTimeout(-1);

        hikari.addDataSourceProperty("noAccessToProcedureBodies", "true");
        hikari.addDataSourceProperty("connectTimeout", String.valueOf(config.getConnectTimeoutMs()));
        hikari.addDataSourceProperty("socketTimeout", String.valueOf(config.getSocketTimeoutMs()));
        hikari.addDataSourceProperty("sslMode", config.getSslMode());
        if (config.getTrustStore() != null) {
            hikari.addDataSourceProperty("trustCertificateKeyStoreUrl",
                    config.getTrustStore().toUri().toString());
            hikari.addDataSourceProperty("trustCertificateKeyStoreType", "PKCS12");
            hikari.addDataSourceProperty("trustCertificateKeyStorePassword",
                    config.getTrustStorePassword());
        }

        return new HikariDataSource(hikari);
    }
}
