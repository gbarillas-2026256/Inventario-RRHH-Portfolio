package org.gbarillas.inventariorrhh.model;

import java.time.LocalDateTime;

/** Extravio registrado en una visita, para auditoria. */
public class ExtravioItem {

    private final int idDetalle;
    private final int idVisita;
    private final LocalDateTime fechaVisita;
    private final String empleadoId;
    private final String empleado;
    private final String idMaterial;
    private final String nombreMaterial;
    private final int cantidad;
    private final String numeroDenuncia;
    private final String observaciones;
    private final int idUsuario;
    private final String usuario;
    private final int idPersona;
    private final String nombrePersona;

    public ExtravioItem(int idDetalle, int idVisita, LocalDateTime fechaVisita,
                        String empleadoId, String empleado, String idMaterial, String nombreMaterial,
                        int cantidad, String numeroDenuncia, String observaciones,
                        int idUsuario, String usuario, int idPersona, String nombrePersona) {
        this.idDetalle = idDetalle;
        this.idVisita = idVisita;
        this.fechaVisita = fechaVisita;
        this.empleadoId = empleadoId;
        this.empleado = empleado;
        this.idMaterial = idMaterial;
        this.nombreMaterial = nombreMaterial;
        this.cantidad = cantidad;
        this.numeroDenuncia = numeroDenuncia;
        this.observaciones = observaciones;
        this.idUsuario = idUsuario;
        this.usuario = usuario;
        this.idPersona = idPersona;
        this.nombrePersona = nombrePersona;
    }

    public int getIdDetalle() {
        return idDetalle;
    }

    public int getIdVisita() {
        return idVisita;
    }

    public LocalDateTime getFechaVisita() {
        return fechaVisita;
    }

    public String getEmpleadoId() {
        return empleadoId;
    }

    public String getEmpleado() {
        return empleado;
    }

    public String getIdMaterial() {
        return idMaterial;
    }

    public String getNombreMaterial() {
        return nombreMaterial;
    }

    public int getCantidad() {
        return cantidad;
    }

    public String getNumeroDenuncia() {
        return numeroDenuncia;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public int getIdUsuario() {
        return idUsuario;
    }

    public String getUsuario() {
        return usuario;
    }

    public int getIdPersona() {
        return idPersona;
    }

    public String getNombrePersona() {
        return nombrePersona;
    }
}
