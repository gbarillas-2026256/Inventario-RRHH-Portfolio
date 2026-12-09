package org.gbarillas.inventariorrhh.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Set;

/**
 * Configuración de conexión a MySQL leída desde {@code %USERPROFILE%\.inventario-rrhh\app.properties}.
 */
public class AppConfig {

    public static final String DEFAULT_SSL_MODE = "VERIFY_CA";
    public static final int DEFAULT_CONNECT_TIMEOUT_MS = 5000;
    public static final int DEFAULT_SOCKET_TIMEOUT_MS = 30000;
    /** Clave del truststore propio: no es secreta (solo guarda certificados publicos), pero Java exige una. */
    public static final String DEFAULT_TRUSTSTORE_PASSWORD = "changeit";

    private static final Set<String> ALLOWED_SSL_MODES = Set.of(
            "PREFERRED", "REQUIRED", "VERIFY_CA", "VERIFY_IDENTITY"
    );

    private final String host;
    private final int port;
    private final String name;
    private final String user;
    private final String password;
    private final String sslMode;
    private final int connectTimeoutMs;
    private final int socketTimeoutMs;
    private final Path trustStore;
    private final String trustStorePassword;

    private AppConfig(String host, int port, String name, String user, String password,
                      String sslMode, int connectTimeoutMs, int socketTimeoutMs,
                      Path trustStore, String trustStorePassword) {
        this.host = host;
        this.port = port;
        this.name = name;
        this.user = user;
        this.password = password;
        this.sslMode = sslMode;
        this.connectTimeoutMs = connectTimeoutMs;
        this.socketTimeoutMs = socketTimeoutMs;
        this.trustStore = trustStore;
        this.trustStorePassword = trustStorePassword;
    }

    public static Path defaultPath() {
        return Path.of(System.getProperty("user.home"), ".inventario-rrhh", "app.properties");
    }

    public static AppConfig load() {
        return load(defaultPath());
    }

    public static AppConfig load(Path path) {
        Properties props = new Properties();

        try (var inputStream = Files.newInputStream(path)) {
            props.load(inputStream);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "No se pudo encontrar o leer el archivo de configuración en: " + path, e);
        }

        return fromProperties(props);
    }

    public static AppConfig fromProperties(Properties props) {
        if (props == null) {
            throw new IllegalStateException("La configuración no puede ser nula.");
        }

        return new AppConfig(
                required(props, "db.host"),
                parsePort(required(props, "db.port")),
                required(props, "db.name"),
                required(props, "db.user"),
                required(props, "db.password"),
                parseSslMode(props.getProperty("db.sslMode")),
                parsePositiveInt(props.getProperty("db.connectTimeout"), "db.connectTimeout", DEFAULT_CONNECT_TIMEOUT_MS),
                parsePositiveInt(props.getProperty("db.socketTimeout"), "db.socketTimeout", DEFAULT_SOCKET_TIMEOUT_MS),
                parseTrustStore(props.getProperty("db.trustStore")),
                parseTrustStorePassword(props.getProperty("db.trustStorePassword"))
        );
    }

    private static String required(Properties props, String key) {
        String value = props.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Falta la propiedad obligatoria en la configuración: " + key);
        }
        return value.strip();
    }

    private static int parsePort(String value) {
        try {
            int port = Integer.parseInt(value);
            if (port < 1 || port > 65535) {
                throw new IllegalStateException("db.port debe estar entre 1 y 65535, pero se encontró: " + value);
            }
            return port;
        } catch (NumberFormatException e) {
            throw new IllegalStateException("db.port debe ser un número entero, pero se encontró: " + value, e);
        }
    }

    private static String parseSslMode(String value) {
        if (value == null || value.isBlank()) {
            return DEFAULT_SSL_MODE;
        }
        String normalized = value.strip().toUpperCase();
        if (!ALLOWED_SSL_MODES.contains(normalized)) {
            throw new IllegalStateException(
                    "db.sslMode debe ser uno de PREFERRED, REQUIRED, VERIFY_CA o VERIFY_IDENTITY, pero se encontró: " + value);
        }
        return normalized;
    }

    /** Truststore propio (PKCS12) con la CA de MySQL. Opcional: sin el, Java usa el cacerts del JDK. */
    private static Path parseTrustStore(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        final Path path;
        try {
            path = Path.of(value.strip());
        } catch (java.nio.file.InvalidPathException e) {
            throw new IllegalStateException("db.trustStore no es una ruta valida: " + value, e);
        }
        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException("db.trustStore apunta a un archivo que no existe: " + path);
        }
        return path;
    }

    private static String parseTrustStorePassword(String value) {
        return (value == null || value.isBlank()) ? DEFAULT_TRUSTSTORE_PASSWORD : value.strip();
    }

    private static int parsePositiveInt(String value, String key, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(value.strip());
            if (parsed <= 0) {
                throw new IllegalStateException(key + " debe ser mayor que 0, pero se encontró: " + value);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalStateException(key + " debe ser un número entero positivo, pero se encontró: " + value, e);
        }
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    public String getName() {
        return name;
    }

    public String getUser() {
        return user;
    }

    public String getPassword() {
        return password;
    }

    public String getSslMode() {
        return sslMode;
    }

    public int getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public int getSocketTimeoutMs() {
        return socketTimeoutMs;
    }

    /** Ruta del truststore propio, o {@code null} si se usa el del JDK. */
    public Path getTrustStore() {
        return trustStore;
    }

    public String getTrustStorePassword() {
        return trustStorePassword;
    }
}
