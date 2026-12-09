package org.gbarillas.inventariorrhh.model;

import java.time.LocalDateTime;

/** Metadatos de una imagen de oficio o requisicion adjunta a una solicitud. */
public class DocumentoSolicitudItem {

    private final int idDocumento;
    private final int idSolicitud;
    private final String tipoDocumento;
    private final String nombreArchivo;
    private final String tipoMime;
    private final int tamanoBytes;
    private final String hashSha256;
    private final LocalDateTime fechaCarga;

    public DocumentoSolicitudItem(int idDocumento, int idSolicitud, String tipoDocumento,
                                  String nombreArchivo, String tipoMime, int tamanoBytes,
                                  String hashSha256, LocalDateTime fechaCarga) {
        this.idDocumento = idDocumento;
        this.idSolicitud = idSolicitud;
        this.tipoDocumento = tipoDocumento;
        this.nombreArchivo = nombreArchivo;
        this.tipoMime = tipoMime;
        this.tamanoBytes = tamanoBytes;
        this.hashSha256 = hashSha256;
        this.fechaCarga = fechaCarga;
    }

    public int getIdDocumento() {
        return idDocumento;
    }

    public int getIdSolicitud() {
        return idSolicitud;
    }

    public String getTipoDocumento() {
        return tipoDocumento;
    }

    public String getNombreArchivo() {
        return nombreArchivo;
    }

    public String getTipoMime() {
        return tipoMime;
    }

    public int getTamanoBytes() {
        return tamanoBytes;
    }

    public String getHashSha256() {
        return hashSha256;
    }

    public LocalDateTime getFechaCarga() {
        return fechaCarga;
    }
}
