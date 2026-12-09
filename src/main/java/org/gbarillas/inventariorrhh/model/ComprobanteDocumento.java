package org.gbarillas.inventariorrhh.model;

import java.time.LocalDateTime;

/**
 * Representa el comprobante de visita firmado y escaneado recuperado de la base de datos.
 */
public class ComprobanteDocumento {

    private final int idDocumento;
    private final int idVisita;
    private final String nombreArchivo;
    private final String tipoMime;
    private final int tamanoBytes;
    private final String hashSha256;
    private final byte[] imagen;
    private final LocalDateTime fechaSubida;

    public ComprobanteDocumento(int idDocumento, int idVisita, String nombreArchivo,
                                String tipoMime, int tamanoBytes, String hashSha256,
                                byte[] imagen, LocalDateTime fechaSubida) {
        this.idDocumento = idDocumento;
        this.idVisita = idVisita;
        this.nombreArchivo = nombreArchivo;
        this.tipoMime = tipoMime;
        this.tamanoBytes = tamanoBytes;
        this.hashSha256 = hashSha256;
        this.imagen = imagen;
        this.fechaSubida = fechaSubida;
    }

    public int getIdDocumento() { return idDocumento; }
    public int getIdVisita() { return idVisita; }
    public String getNombreArchivo() { return nombreArchivo; }
    public String getTipoMime() { return tipoMime; }
    public int getTamanoBytes() { return tamanoBytes; }
    public String getHashSha256() { return hashSha256; }
    public byte[] getImagen() { return imagen; }
    public LocalDateTime getFechaSubida() { return fechaSubida; }
}
