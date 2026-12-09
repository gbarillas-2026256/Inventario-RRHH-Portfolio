package org.gbarillas.inventariorrhh.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Representa un evento del calendario institucional (feriados, asuetos, eventos).
 * Proviene del procedimiento sp_listar_eventos_calendario.
 */
public class EventoCalendarioItem {

    private final int idEvento;
    private final String titulo;
    private final String descripcion;
    private final LocalDate fechaInicio;
    private final LocalDate fechaFin;
    private final String tipoEvento;
    private final String aplicaA;
    private final boolean activo;
    private final String creadoPor;
    private final String nombreCreador;
    private final LocalDateTime fechaCreacion;

    public EventoCalendarioItem(int idEvento, String titulo, String descripcion,
                                 LocalDate fechaInicio, LocalDate fechaFin,
                                 String tipoEvento, String aplicaA, boolean activo,
                                 String creadoPor, String nombreCreador,
                                 LocalDateTime fechaCreacion) {
        this.idEvento = idEvento;
        this.titulo = titulo;
        this.descripcion = descripcion;
        this.fechaInicio = fechaInicio;
        this.fechaFin = fechaFin;
        this.tipoEvento = tipoEvento;
        this.aplicaA = aplicaA;
        this.activo = activo;
        this.creadoPor = creadoPor;
        this.nombreCreador = nombreCreador;
        this.fechaCreacion = fechaCreacion;
    }

    public int getIdEvento() { return idEvento; }
    public String getTitulo() { return titulo; }
    public String getDescripcion() { return descripcion != null ? descripcion : ""; }
    public LocalDate getFechaInicio() { return fechaInicio; }
    public LocalDate getFechaFin() { return fechaFin; }
    public String getTipoEvento() { return tipoEvento; }
    public String getAplicaA() { return aplicaA; }
    public boolean isActivo() { return activo; }
    public String getCreadoPor() { return creadoPor; }
    public String getNombreCreador() { return nombreCreador != null ? nombreCreador : creadoPor; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }

    /** Texto legible del tipo de evento para la UI */
    public String getTipoEventoTexto() {
        return switch (tipoEvento) {
            case "FERIADO_NACIONAL" -> "Feriado Nacional";
            case "ASUETO_CONGRESO" -> "Asueto del Congreso";
            case "FERIA_LOCAL" -> "Feria Local";
            case "EVENTO_INSTITUCIONAL" -> "Evento Institucional";
            default -> tipoEvento;
        };
    }

    /** Verifica si una fecha cae dentro del rango del evento */
    public boolean contieneAlDia(LocalDate dia) {
        return !dia.isBefore(fechaInicio) && !dia.isAfter(fechaFin);
    }
}
