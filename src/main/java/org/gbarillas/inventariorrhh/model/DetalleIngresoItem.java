package org.gbarillas.inventariorrhh.model;

/** Linea de un ingreso, con lo ya devuelto al proveedor. */
public class DetalleIngresoItem {

    private final int idDetalleIngreso;
    private final int idIngreso;
    private final Integer idDetalleSolicitud;
    private final String idMaterial;
    private final String nombreMaterial;
    private final int cantidad;
    private final String estadoMaterial;
    private final boolean materialAdicional;
    private final String observaciones;
    private final int cantidadDevuelta;
    private final int cantidadDisponibleDevolver;

    public DetalleIngresoItem(int idDetalleIngreso, int idIngreso, Integer idDetalleSolicitud,
                              String idMaterial, String nombreMaterial, int cantidad,
                              String estadoMaterial, boolean materialAdicional, String observaciones,
                              int cantidadDevuelta, int cantidadDisponibleDevolver) {
        this.idDetalleIngreso = idDetalleIngreso;
        this.idIngreso = idIngreso;
        this.idDetalleSolicitud = idDetalleSolicitud;
        this.idMaterial = idMaterial;
        this.nombreMaterial = nombreMaterial;
        this.cantidad = cantidad;
        this.estadoMaterial = estadoMaterial;
        this.materialAdicional = materialAdicional;
        this.observaciones = observaciones;
        this.cantidadDevuelta = cantidadDevuelta;
        this.cantidadDisponibleDevolver = cantidadDisponibleDevolver;
    }

    public int getIdDetalleIngreso() {
        return idDetalleIngreso;
    }

    public int getIdIngreso() {
        return idIngreso;
    }

    public Integer getIdDetalleSolicitud() {
        return idDetalleSolicitud;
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

    public String getEstadoMaterial() {
        return estadoMaterial;
    }

    public boolean isMaterialAdicional() {
        return materialAdicional;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public int getCantidadDevuelta() {
        return cantidadDevuelta;
    }

    public int getCantidadDisponibleDevolver() {
        return cantidadDisponibleDevolver;
    }
}
