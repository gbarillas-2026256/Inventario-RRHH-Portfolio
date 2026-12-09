package org.gbarillas.inventariorrhh.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Representa una solicitud de ausencia (vacaciones, suspensión, permiso).
 * Proviene del procedimiento sp_listar_solicitudes_ausencia.
 */
public class SolicitudAusenciaItem {

    private final int idSolicitud;
    private final int idPersona;
    private final String nombrePersona;
    private final String tipoSolicitud;
    private final LocalDate fechaInicio;
    private final LocalDate fechaFin;
    private final int diasHabiles;
    private final String motivo;
    private final String documentoReferencia;
    private final String estado;
    private final LocalDateTime fechaRegistro;
    private final String registradoPor;
    private final String nombreRegistro;
    private final LocalDateTime fechaResolucion;
    private final String resueltoPor;
    private final String nombreResolucion;
    private final String observacionesResolucion;

    public SolicitudAusenciaItem(int idSolicitud, int idPersona, String nombrePersona,
                                  String tipoSolicitud, LocalDate fechaInicio, LocalDate fechaFin,
                                  int diasHabiles, String motivo, String documentoReferencia,
                                  String estado, LocalDateTime fechaRegistro,
                                  String registradoPor, String nombreRegistro,
                                  LocalDateTime fechaResolucion, String resueltoPor,
                                  String nombreResolucion, String observacionesResolucion) {
        this.idSolicitud = idSolicitud;
        this.idPersona = idPersona;
        this.nombrePersona = nombrePersona;
        this.tipoSolicitud = tipoSolicitud;
        this.fechaInicio = fechaInicio;
        this.fechaFin = fechaFin;
        this.diasHabiles = diasHabiles;
        this.motivo = motivo;
        this.documentoReferencia = documentoReferencia;
        this.estado = estado;
        this.fechaRegistro = fechaRegistro;
        this.registradoPor = registradoPor;
        this.nombreRegistro = nombreRegistro;
        this.fechaResolucion = fechaResolucion;
        this.resueltoPor = resueltoPor;
        this.nombreResolucion = nombreResolucion;
        this.observacionesResolucion = observacionesResolucion;
    }

    public int getIdSolicitud() { return idSolicitud; }
    public int getIdPersona() { return idPersona; }
    public String getNombrePersona() { return nombrePersona; }
    public String getTipoSolicitud() { return tipoSolicitud; }
    public LocalDate getFechaInicio() { return fechaInicio; }
    public LocalDate getFechaFin() { return fechaFin; }
    public int getDiasHabiles() { return diasHabiles; }
    public String getMotivo() { return motivo != null ? motivo : ""; }
    public String getDocumentoReferencia() { return documentoReferencia; }
    public String getEstado() { return estado; }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }
    public String getRegistradoPor() { return registradoPor; }
    public String getNombreRegistro() { return nombreRegistro; }
    public LocalDateTime getFechaResolucion() { return fechaResolucion; }
    public String getResueltoPor() { return resueltoPor; }
    public String getNombreResolucion() { return nombreResolucion; }
    public String getObservacionesResolucion() { return observacionesResolucion != null ? observacionesResolucion : ""; }

    /** Texto legible del tipo de solicitud */
    public String getTipoSolicitudTexto() {
        return switch (tipoSolicitud) {
            case "VACACIONES" -> "Vacaciones";
            case "SUSPENSION" -> "Suspensión";
            case "PERMISO_CON_GOCE" -> "Permiso con Goce";
            case "PERMISO_SIN_GOCE" -> "Permiso sin Goce";
            default -> tipoSolicitud;
        };
    }

    /** Texto del periodo para tablas */
    public String getPeriodoTexto() {
        return fechaInicio + " al " + fechaFin + " (" + diasHabiles + " días hábiles)";
    }

    /** Verifica si una fecha cae dentro del rango de la ausencia */
    public boolean contieneAlDia(LocalDate dia) {
        return !dia.isBefore(fechaInicio) && !dia.isAfter(fechaFin);
    }
}
