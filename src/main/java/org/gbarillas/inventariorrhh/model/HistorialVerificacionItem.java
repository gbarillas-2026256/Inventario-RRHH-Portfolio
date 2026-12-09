package org.gbarillas.inventariorrhh.model;

import java.time.LocalDateTime;

/**
 * Representa un registro histórico de revisión física para un bien patrimonial.
 */
public class HistorialVerificacionItem {

    private final int idVerificacion;
    private final LocalDateTime fechaVerificacion;
    private final String verificacion;
    private final String estadoFisico;
    private final String observaciones;
    private final Integer idReporte;
    private final String usuarioRegistro;
    private final String personaVerifico;

    public HistorialVerificacionItem(int idVerificacion, LocalDateTime fechaVerificacion,
                                     String verificacion, String estadoFisico,
                                     String observaciones, Integer idReporte,
                                     String usuarioRegistro, String personaVerifico) {
        this.idVerificacion = idVerificacion;
        this.fechaVerificacion = fechaVerificacion;
        this.verificacion = verificacion;
        this.estadoFisico = estadoFisico;
        this.observaciones = observaciones;
        this.idReporte = idReporte;
        this.usuarioRegistro = usuarioRegistro;
        this.personaVerifico = personaVerifico;
    }

    public int getIdVerificacion() {
        return idVerificacion;
    }

    public LocalDateTime getFechaVerificacion() {
        return fechaVerificacion;
    }

    public String getVerificacion() {
        return verificacion;
    }

    public String getEstadoFisico() {
        return estadoFisico != null ? estadoFisico : "—";
    }

    public String getObservaciones() {
        return observaciones != null ? observaciones : "";
    }

    public Integer getIdReporte() {
        return idReporte;
    }

    public String getUsuarioRegistro() {
        return usuarioRegistro;
    }

    public String getPersonaVerifico() {
        return personaVerifico;
    }
}
