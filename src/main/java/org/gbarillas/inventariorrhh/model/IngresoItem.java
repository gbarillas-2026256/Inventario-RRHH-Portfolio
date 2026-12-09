package org.gbarillas.inventariorrhh.model;

import java.time.LocalDateTime;

/** Encabezado de un ingreso de material recibido. */
public class IngresoItem {

    private final int idIngreso;
    private final int idSolicitud;
    private final LocalDateTime fechaIngreso;
    private final int idUsuario;
    private final String usuario;
    private final int idPersona;
    private final String nombrePersona;
    private final String observaciones;
    private final Integer idProveedor;
    private final String proveedor;
    private final String solicitadoA;
    private final int lineas;
    private final int totalRecibido;

    public IngresoItem(int idIngreso, int idSolicitud, LocalDateTime fechaIngreso,
                       int idUsuario, String usuario, int idPersona, String nombrePersona,
                       String observaciones, Integer idProveedor, String proveedor,
                       String solicitadoA, int lineas, int totalRecibido) {
        this.idIngreso = idIngreso;
        this.idSolicitud = idSolicitud;
        this.fechaIngreso = fechaIngreso;
        this.idUsuario = idUsuario;
        this.usuario = usuario;
        this.idPersona = idPersona;
        this.nombrePersona = nombrePersona;
        this.observaciones = observaciones;
        this.idProveedor = idProveedor;
        this.proveedor = proveedor;
        this.solicitadoA = solicitadoA;
        this.lineas = lineas;
        this.totalRecibido = totalRecibido;
    }

    public int getIdIngreso() {
        return idIngreso;
    }

    public int getIdSolicitud() {
        return idSolicitud;
    }

    public LocalDateTime getFechaIngreso() {
        return fechaIngreso;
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

    public String getObservaciones() {
        return observaciones;
    }

    public Integer getIdProveedor() {
        return idProveedor;
    }

    public String getProveedor() {
        return proveedor;
    }

    public String getSolicitadoA() {
        return solicitadoA;
    }

    public int getLineas() {
        return lineas;
    }

    public int getTotalRecibido() {
        return totalRecibido;
    }

    @Override
    public String toString() {
        return "#" + idIngreso + " - solicitud #" + idSolicitud;
    }
}
