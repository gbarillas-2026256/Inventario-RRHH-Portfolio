package org.gbarillas.inventariorrhh.model;

import java.time.LocalDateTime;

/** Devolucion registrada contra una linea de ingreso. */
public class DevolucionProveedorItem {

    private final int idDevolucion;
    private final LocalDateTime fechaDevolucion;
    private final int idUsuario;
    private final String usuario;
    private final int idPersona;
    private final String nombrePersona;
    private final Integer idProveedor;
    private final String proveedor;
    private final String proveedorTexto;
    private final int idDetalleIngreso;
    private final String idMaterial;
    private final String nombreMaterial;
    private final int cantidad;
    private final String motivo;

    public DevolucionProveedorItem(int idDevolucion, LocalDateTime fechaDevolucion,
                                   int idUsuario, String usuario, int idPersona, String nombrePersona,
                                   Integer idProveedor, String proveedor, String proveedorTexto,
                                   int idDetalleIngreso, String idMaterial, String nombreMaterial,
                                   int cantidad, String motivo) {
        this.idDevolucion = idDevolucion;
        this.fechaDevolucion = fechaDevolucion;
        this.idUsuario = idUsuario;
        this.usuario = usuario;
        this.idPersona = idPersona;
        this.nombrePersona = nombrePersona;
        this.idProveedor = idProveedor;
        this.proveedor = proveedor;
        this.proveedorTexto = proveedorTexto;
        this.idDetalleIngreso = idDetalleIngreso;
        this.idMaterial = idMaterial;
        this.nombreMaterial = nombreMaterial;
        this.cantidad = cantidad;
        this.motivo = motivo;
    }

    public int getIdDevolucion() {
        return idDevolucion;
    }

    public LocalDateTime getFechaDevolucion() {
        return fechaDevolucion;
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

    public String getProveedorTexto() {
        return proveedorTexto;
    }

    public int getIdDetalleIngreso() {
        return idDetalleIngreso;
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

    public String getMotivo() {
        return motivo;
    }
}
