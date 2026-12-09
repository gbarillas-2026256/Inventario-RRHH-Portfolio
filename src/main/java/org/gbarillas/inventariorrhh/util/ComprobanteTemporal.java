package org.gbarillas.inventariorrhh.util;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Utilidades de seguridad y ciclo de vida para comprobantes firmados:
 * - Validación de firma binaria (magic bytes) para JPEG y PNG.
 * - Derivación estricta de extensión desde {@code tipo_mime}.
 * - Creación de archivos temporales en carpeta privada del usuario y limpieza automática al cerrar.
 */
public final class ComprobanteTemporal {

    private static final byte[] PNG_MAGIC = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };
    private static final byte[] JPEG_MAGIC = new byte[]{
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF
    };

    private static final long ANTIGUEDAD_LIMPIEZA_MS = 60L * 60L * 1000L; // 1 hora
    private static final Set<Path> ARCHIVOS_TEMPORALES = ConcurrentHashMap.newKeySet();

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(
                ComprobanteTemporal::limpiarTemporales,
                "limpieza-comprobantes-temporales"
        ));
    }

    private ComprobanteTemporal() {
    }

    public static Path directorioTemporalPorDefecto() {
        return Path.of(System.getProperty("user.home"), ".inventario-rrhh", "temp");
    }

    /**
     * Detecta el MIME real inspeccionando los magic bytes del archivo.
     *
     * @return {@code "image/png"}, {@code "image/jpeg"} o {@code null} si no coincide.
     */
    public static String detectarMimePorMagicBytes(byte[] bytes) {
        if (bytes == null) {
            return null;
        }
        if (bytes.length >= PNG_MAGIC.length && coincidePrefijo(bytes, PNG_MAGIC)) {
            return "image/png";
        }
        if (bytes.length >= JPEG_MAGIC.length && coincidePrefijo(bytes, JPEG_MAGIC)) {
            return "image/jpeg";
        }
        return null;
    }

    private static boolean coincidePrefijo(byte[] data, byte[] magic) {
        for (int i = 0; i < magic.length; i++) {
            if (data[i] != magic[i]) {
                return false;
            }
        }
        return true;
    }

    /**
     * Devuelve la extensión segura únicamente a partir del tipo MIME verificado.
     */
    public static String extensionPorMime(String tipoMime) {
        if ("image/png".equalsIgnoreCase(tipoMime)) {
            return ".png";
        }
        if ("image/jpeg".equalsIgnoreCase(tipoMime)) {
            return ".jpg";
        }
        throw new IllegalArgumentException("Tipo MIME de comprobante no permitido: " + tipoMime);
    }

    /**
     * Extrae el nombre base del archivo y lo limita a 120 caracteres para cumplir la columna SQL.
     */
    public static String sanitizarNombreArchivo(String nombreOriginal) {
        if (nombreOriginal == null || nombreOriginal.isBlank()) {
            return "comprobante.jpg";
        }
        Path fileName = Path.of(nombreOriginal.strip()).getFileName();
        String limpio = (fileName != null ? fileName.toString() : "comprobante.jpg")
                .replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]", "_")
                .strip();
        if (limpio.isBlank()) {
            return "comprobante.jpg";
        }
        if (limpio.length() > 120) {
            int dot = limpio.lastIndexOf('.');
            if (dot > 0 && limpio.length() - dot <= 10) {
                String ext = limpio.substring(dot);
                limpio = limpio.substring(0, 120 - ext.length()) + ext;
            } else {
                limpio = limpio.substring(0, 120);
            }
        }
        return limpio;
    }

    public static Path crearArchivoTemporal(int idVisita, String tipoMime, byte[] bytes) throws IOException {
        return crearArchivoTemporal(directorioTemporalPorDefecto(), idVisita, tipoMime, bytes);
    }

    public static Path crearArchivoTemporal(Path baseDir, int idVisita, String tipoMime, byte[] bytes) throws IOException {
        if (bytes == null || bytes.length == 0) {
            throw new IOException("El comprobante recuperado está vacío.");
        }
        String mimeReal = detectarMimePorMagicBytes(bytes);
        if (mimeReal == null) {
            throw new IOException("El archivo recuperado no tiene una firma binaria válida de imagen JPG o PNG.");
        }
        String mimeNormalizado = tipoMime != null ? tipoMime.strip().toLowerCase() : "";
        if (!mimeReal.equals(mimeNormalizado)) {
            throw new IOException("El contenido binario del comprobante (" + mimeReal
                    + ") no coincide con su tipo MIME registrado (" + tipoMime + ").");
        }

        String extension = extensionPorMime(mimeReal);
        Files.createDirectories(baseDir);
        limpiarAntiguosEnDirectorio(baseDir);

        Path tempFile = Files.createTempFile(baseDir, "comprobante_visita_" + idVisita + "_", extension);
        Files.write(tempFile, bytes);
        tempFile.toFile().deleteOnExit();
        ARCHIVOS_TEMPORALES.add(tempFile);
        return tempFile;
    }

    public static void abrirEnVisor(Path tempFile) throws IOException {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Desktop.getDesktop().open(tempFile.toFile());
        } else {
            new ProcessBuilder("explorer.exe", tempFile.toAbsolutePath().toString()).start();
        }
    }

    /**
     * Elimina todos los archivos temporales creados en esta sesión (contienen firmas de empleados).
     */
    public static void limpiarTemporales() {
        for (Path archivo : ARCHIVOS_TEMPORALES) {
            try {
                if (Files.deleteIfExists(archivo)) {
                    ARCHIVOS_TEMPORALES.remove(archivo);
                }
            } catch (IOException ignored) {
                // Puede seguir bloqueado por el visor externo hasta que el usuario lo cierre; deleteOnExit lo intentará al salir
            }
        }
    }

    private static void limpiarAntiguosEnDirectorio(Path baseDir) {
        long corte = System.currentTimeMillis() - ANTIGUEDAD_LIMPIEZA_MS;
        try (var stream = Files.list(baseDir)) {
            stream.filter(Files::isRegularFile)
                  .filter(p -> p.getFileName().toString().startsWith("comprobante_visita_"))
                  .forEach(p -> {
                      try {
                          if (Files.getLastModifiedTime(p).toMillis() < corte) {
                              Files.deleteIfExists(p);
                          }
                      } catch (IOException ignored) {
                      }
                  });
        } catch (IOException ignored) {
        }
    }
}
