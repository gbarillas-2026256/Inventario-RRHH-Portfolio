package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.gbarillas.inventariorrhh.util.ComprobanteTemporal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ComprobanteTemporalTest {

    @TempDir
    Path tempDir;

    private static final byte[] PNG_BYTES = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00
    };
    private static final byte[] JPEG_BYTES = new byte[]{
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10
    };

    @Test
    public void testDetectarMagicBytesYExtensionPorMime() {
        assertEquals("image/png", ComprobanteTemporal.detectarMimePorMagicBytes(PNG_BYTES));
        assertEquals("image/jpeg", ComprobanteTemporal.detectarMimePorMagicBytes(JPEG_BYTES));
        assertNull(ComprobanteTemporal.detectarMimePorMagicBytes(new byte[]{0x01, 0x02, 0x03}));

        assertEquals(".png", ComprobanteTemporal.extensionPorMime("image/png"));
        assertEquals(".jpg", ComprobanteTemporal.extensionPorMime("image/jpeg"));
        assertThrows(IllegalArgumentException.class, () -> ComprobanteTemporal.extensionPorMime("application/x-msdownload"));
    }

    @Test
    public void testSanitizarNombreArchivo() {
        assertEquals("firma.png", ComprobanteTemporal.sanitizarNombreArchivo("../../carpeta/firma.png"));
        String muyLargo = "a".repeat(150) + ".jpg";
        String limpio = ComprobanteTemporal.sanitizarNombreArchivo(muyLargo);
        assertTrue(limpio.length() <= 120);
        assertTrue(limpio.endsWith(".jpg"));
    }

    @Test
    public void testCrearYLimpiarArchivoTemporalSeguro() throws Exception {
        Path tempPng = ComprobanteTemporal.crearArchivoTemporal(tempDir, 42, "image/png", PNG_BYTES);
        assertTrue(Files.exists(tempPng));
        assertTrue(tempPng.getFileName().toString().endsWith(".png"));

        // Debe rechazar si el binario no coincide con el MIME
        assertThrows(IOException.class, () ->
                ComprobanteTemporal.crearArchivoTemporal(tempDir, 42, "image/jpeg", PNG_BYTES));

        ComprobanteTemporal.limpiarTemporales();
        assertFalse(Files.exists(tempPng), "El temporal con firma debe borrarse al limpiar");
    }
}
