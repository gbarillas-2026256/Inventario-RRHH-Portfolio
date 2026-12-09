package org.gbarillas.inventariorrhh.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Representa un reporte en la bandeja de auditoría y gestión de incidencias.
 * Proviene del procedimiento sp_listar_reportes.
 */
public class ReporteDetalladoItem {

    private final int idReporte;
    private final String tipoReporte;
    private final String titulo;
    private final String descripcion;
    private final LocalDate periodoInicio;
    private final LocalDate periodoFin;
    private final String estado;          // PENDIENTE, OBSERVADO, APROBADO
    private final LocalDateTime fechaEnvio;
    private final String emisor;
    private final String nombreEmisor;
    private final int totalCambios;

    public ReporteDetalladoItem(int idReporte, String tipoReporte, String titulo,
                                String descripcion, LocalDate periodoInicio, LocalDate periodoFin,
                                String estado, LocalDateTime fechaEnvio, String emisor,
                                String nombreEmisor, int totalCambios) {
        this.idReporte = idReporte;
        this.tipoReporte = tipoReporte;
        this.titulo = titulo;
        this.descripcion = descripcion;
        this.periodoInicio = periodoInicio;
        this.periodoFin = periodoFin;
        this.estado = estado;
        this.fechaEnvio = fechaEnvio;
        this.emisor = emisor;
        this.nombreEmisor = nombreEmisor;
        this.totalCambios = totalCambios;
    }

    public int getIdReporte() {
        return idReporte;
    }

    public String getTipoReporte() {
        return tipoReporte;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescripcion() {
        return descripcion != null ? descripcion : "";
    }

    public LocalDate getPeriodoInicio() {
        return periodoInicio;
    }

    public LocalDate getPeriodoFin() {
        return periodoFin;
    }

    public String getEstado() {
        return estado;
    }

    public LocalDateTime getFechaEnvio() {
        return fechaEnvio;
    }

    public String getEmisor() {
        return emisor;
    }

    public String getNombreEmisor() {
        return nombreEmisor != null && !nombreEmisor.isBlank() ? nombreEmisor : emisor;
    }

    public int getTotalCambios() {
        return totalCambios;
    }

    public String getPeriodoTexto() {
        if (periodoInicio != null && periodoFin != null) {
            if (periodoInicio.equals(periodoFin)) {
                return periodoInicio.toString();
            }
            return periodoInicio + " al " + periodoFin;
        }
        return "—";
    }
}
