package org.gbarillas.inventariorrhh.model;

import java.time.LocalDateTime;

/**
 * Representa un reporte de auditoría/incidencia.
 */
public class ReporteItem {

    private final int idReporte;
    private final String titulo;
    private final String estado;
    private final LocalDateTime fechaEnvio;

    public ReporteItem(int idReporte, String titulo, String estado, LocalDateTime fechaEnvio) {
        this.idReporte = idReporte;
        this.titulo = titulo;
        this.estado = estado;
        this.fechaEnvio = fechaEnvio;
    }

    public int getIdReporte() {
        return idReporte;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getEstado() {
        return estado;
    }

    public LocalDateTime getFechaEnvio() {
        return fechaEnvio;
    }

    @Override
    public String toString() {
        return "#" + idReporte + " - " + titulo + " (" + estado + ")";
    }
}
