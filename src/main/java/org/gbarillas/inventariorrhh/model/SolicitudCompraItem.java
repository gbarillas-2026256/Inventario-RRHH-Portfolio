package org.gbarillas.inventariorrhh.model;

import java.time.LocalDateTime;

/** Encabezado de una solicitud de compra. */
public class SolicitudCompraItem {

    private final int idSolicitud;
    private final LocalDateTime fechaSolicitud;
    private final int idUsuario;
    private final String usuario;
    private final int idPersona;
    private final String nombrePersona;
    private final Integer idProveedor;
    private final String proveedor;
    private final String solicitadoA;
    private final boolean solicitado;
    private final String observaciones;
    private final String estado;
    private final int lineas;
    private final int totalSolicitado;
    private final int totalRecibido;

    public SolicitudCompraItem(int idSolicitud, LocalDateTime fechaSolicitud,
                               int idUsuario, String usuario, int idPersona, String nombrePersona,
                               Integer idProveedor, String proveedor, String solicitadoA,
                               boolean solicitado, String observaciones, String estado,
                               int lineas, int totalSolicitado, int totalRecibido) {
        this.idSolicitud = idSolicitud;
        this.fechaSolicitud = fechaSolicitud;
        this.idUsuario = idUsuario;
        this.usuario = usuario;
        this.idPersona = idPersona;
        this.nombrePersona = nombrePersona;
        this.idProveedor = idProveedor;
        this.proveedor = proveedor;
        this.solicitadoA = solicitadoA;
        this.solicitado = solicitado;
        this.observaciones = observaciones;
        this.estado = estado;
        this.lineas = lineas;
        this.totalSolicitado = totalSolicitado;
        this.totalRecibido = totalRecibido;
    }

    public int getIdSolicitud() {
        return idSolicitud;
    }

    public LocalDateTime getFechaSolicitud() {
        return fechaSolicitud;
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

    public Integer getIdProveedor() {
        return idProveedor;
    }

    public String getProveedor() {
        return proveedor;
    }

    public String getSolicitadoA() {
        return solicitadoA;
    }

    public boolean isSolicitado() {
        return solicitado;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public String getEstado() {
        return estado;
    }

    public int getLineas() {
        return lineas;
    }

    public int getTotalSolicitado() {
        return totalSolicitado;
    }

    public int getTotalRecibido() {
        return totalRecibido;
    }

    @Override
    public String toString() {
        return "#" + idSolicitud + " - " + (proveedor != null ? proveedor : solicitadoA);
    }
}
