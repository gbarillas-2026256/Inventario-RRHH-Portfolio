package org.gbarillas.inventariorrhh.util;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.sql.SQLException;
import java.sql.SQLTimeoutException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import javafx.application.Platform;
import org.gbarillas.inventariorrhh.security.Sesion;

/**
 * Utilidad centralizada para traducción amigable de errores, registro técnico en
 * {@code %USERPROFILE%\.inventario-rrhh\errores.log} y manejador global de excepciones.
 */
public final class Errores {

    private static final DateTimeFormatter FMT_LOG = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final long MAX_LOG_BYTES = 5L * 1024L * 1024L;
    private static final Object LOG_LOCK = new Object();

    private Errores() {
    }

    public static Path logPath() {
        return Path.of(System.getProperty("user.home"), ".inventario-rrhh", "errores.log");
    }

    /**
     * Instala un manejador global para capturar excepciones no controladas en JavaFX
     * o en hilos secundarios sin cerrar en silencio.
     */
    public static void instalarManejadorGlobal() {
        Thread.setDefaultUncaughtExceptionHandler((thread, ex) -> {
            registrar("Excepción no controlada en hilo " + thread.getName(), ex);
            Runnable mostrarDialogo = () -> Alertas.error("Error inesperado", mensajeVisible(ex));
            try {
                if (Platform.isFxApplicationThread()) {
                    mostrarDialogo.run();
                } else {
                    Platform.runLater(mostrarDialogo);
                }
            } catch (IllegalStateException ignored) {
                // Toolkit de JavaFX aún no iniciado o ya cerrado
            }
        });
    }

    /**
     * Registra el error técnico en el log por defecto y muestra un mensaje entendible en pantalla.
     */
    public static void mostrar(String titulo, String contexto, Throwable error) {
        registrar(contexto, error);
        String mensaje = mensajeVisible(error);
        Runnable show = () -> Alertas.error(titulo, mensaje);
        try {
            if (Platform.isFxApplicationThread()) {
                show.run();
            } else {
                Platform.runLater(show);
            }
        } catch (IllegalStateException ignored) {
            // Entorno sin toolkit FX (ej. pruebas unitarias)
        }
    }

    public static void registrar(String contexto, Throwable error) {
        registrar(logPath(), contexto, error);
    }

    public static void registrar(Path logFile, String contexto, Throwable error) {
        if (logFile == null || error == null) {
            return;
        }
        Throwable causa = unwrap(error);
        StringBuilder entry = new StringBuilder();
        entry.append('[').append(LocalDateTime.now().format(FMT_LOG)).append("] ");
        entry.append(contexto != null && !contexto.isBlank() ? contexto : "Operación").append('\n');
        entry.append("Tipo: ").append(causa.getClass().getName()).append('\n');
        if (causa instanceof SQLException sqlEx) {
            entry.append("SQLState: ").append(sqlEx.getSQLState())
                 .append(" | ErrorCode: ").append(sqlEx.getErrorCode()).append('\n');
        }
        StringWriter sw = new StringWriter();
        causa.printStackTrace(new PrintWriter(sw));
        entry.append(sw).append('\n');

        synchronized (LOG_LOCK) {
            try {
                Path parent = logFile.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                if (Files.exists(logFile) && Files.size(logFile) >= MAX_LOG_BYTES) {
                    Path backup = logFile.resolveSibling(logFile.getFileName() + ".1");
                    Files.move(logFile, backup, StandardCopyOption.REPLACE_EXISTING);
                }
                Files.writeString(
                        logFile,
                        entry.toString(),
                        StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE,
                        StandardOpenOption.APPEND
                );
            } catch (IOException ioEx) {
                System.err.println("No se pudo escribir en errores.log: " + ioEx.getMessage());
            }
        }
    }

    /**
     * Devuelve un mensaje generico cuando la sesion activa es de prueba, para
     * no revelar detalles tecnicos ni credenciales de la instalacion.
     */
    private static String mensajeVisible(Throwable error) {
        try {
            var sesion = Sesion.get().getUserSession();
            if (sesion != null && sesion.isMasked()) {
                return "La operación no está disponible en el modo de prueba o no se pudo completar.\n"
                        + "Intente nuevamente.";
            }
        } catch (RuntimeException ignored) {
            // Sin sesión inicializada: se usa el mensaje técnico normal.
        }
        return mensajeAmigable(error);
    }

    /**
     * Convierte una excepción técnica en un mensaje claro para el usuario final.
     */
    public static String mensajeAmigable(Throwable error) {
        if (error == null) {
            return "Ocurrió un error desconocido.";
        }
        Throwable causa = unwrap(error);

        if (causa instanceof IllegalStateException ise && ise.getMessage() != null && !ise.getMessage().isBlank()) {
            return ise.getMessage();
        }
        if (causa instanceof IllegalArgumentException iae && iae.getMessage() != null && !iae.getMessage().isBlank()) {
            return iae.getMessage();
        }
        if (causa instanceof SecurityException se && se.getMessage() != null && !se.getMessage().isBlank()) {
            return se.getMessage();
        }
        if (causa instanceof IOException) {
            return "No se pudo leer o guardar el archivo.\nVerifique que la ruta exista y que el archivo no esté abierto en otro programa.";
        }
        if (causa instanceof SQLException sqlEx) {
            return traducirSqlException(sqlEx);
        }

        if (contieneMensaje(causa, "PKIX") || contieneMensaje(causa, "SSL") || contieneMensaje(causa, "certificate")) {
            return "No se pudo verificar el certificado TLS del servidor MySQL.\n"
                    + "Instale el certificado CA en cacerts o verifique db.sslMode en app.properties.";
        }

        return "Ocurrió un error inesperado.\nEl detalle técnico se guardó en: " + logPath();
    }

    private static String traducirSqlException(SQLException ex) {
        String state = ex.getSQLState() != null ? ex.getSQLState() : "";
        int code = ex.getErrorCode();
        String msg = ex.getMessage() != null ? ex.getMessage().strip() : "";

        // Mensajes de negocio explícitos emitidos con SIGNAL SQLSTATE '45000'
        if ("45000".equals(state) || code == 1644) {
            return !msg.isEmpty() ? msg : "La operación fue rechazada por las reglas de negocio de la base de datos.";
        }

        if (contieneMensaje(ex, "PKIX") || contieneMensaje(ex, "TrustAnchor")
                || contieneMensaje(ex, "SSLHandshakeException") || contieneMensaje(ex, "certificate")) {
            return "Error de certificado TLS al conectar con MySQL.\n"
                    + "Verifique que el certificado CA del servidor esté instalado en %JAVA_HOME%\\lib\\security\\cacerts "
                    + "o revise db.sslMode en app.properties.";
        }

        if (ex instanceof SQLTimeoutException
                || state.startsWith("08")
                || contieneCausa(ex, java.net.SocketTimeoutException.class)
                || contieneCausa(ex, java.net.ConnectException.class)
                || contieneCausa(ex, java.net.UnknownHostException.class)) {
            return "No se pudo comunicar con el servidor de base de datos (red no disponible o tiempo de espera agotado).\n"
                    + "Verifique su conexión a la red interna e intente nuevamente.";
        }

        if ("28000".equals(state) || code == 1045) {
            return "MySQL rechazó las credenciales técnicas de conexión.\nRevise db.user y db.password en app.properties.";
        }

        if ("42000".equals(state) || code == 1142 || code == 1370) {
            return "Su cuenta técnica de base de datos no tiene permisos para ejecutar esta operación.";
        }

        if (code == 1062) {
            return "Ya existe un registro con ese identificador o código único.";
        }

        if ("23000".equals(state) || code == 1451 || code == 1452) {
            return "No se pudo completar la operación porque incumple una relación o restricción de integridad en la base de datos.";
        }

        if ("22001".equals(state) || code == 1406) {
            return "Uno de los textos ingresados supera la longitud máxima permitida.";
        }

        return "Error de base de datos"
                + (!state.isEmpty() ? " (SQL " + state + ")" : "")
                + ".\nEl detalle técnico se guardó en: " + logPath();
    }

    public static Throwable unwrap(Throwable error) {
        Throwable actual = error;
        while ((actual instanceof CompletionException || actual instanceof ExecutionException)
                && actual.getCause() != null) {
            actual = actual.getCause();
        }
        return actual;
    }

    private static boolean contieneCausa(Throwable error, Class<? extends Throwable> tipo) {
        Throwable actual = error;
        while (actual != null) {
            if (tipo.isInstance(actual)) {
                return true;
            }
            actual = actual.getCause();
        }
        return false;
    }

    private static boolean contieneMensaje(Throwable error, String fragmento) {
        Throwable actual = error;
        String needle = fragmento.toLowerCase();
        while (actual != null) {
            if (actual.getMessage() != null && actual.getMessage().toLowerCase().contains(needle)) {
                return true;
            }
            actual = actual.getCause();
        }
        return false;
    }
}
