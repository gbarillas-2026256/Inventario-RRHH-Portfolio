package org.gbarillas.inventariorrhh.model;

/** Linea temporal mientras se arma un ingreso en pantalla. */
public class LineaIngresoDraft {

    private final Integer idDetalleSolicitud;
    private final String idMaterial;
    private final String nombreMaterial;
    private final int cantidad;
    private final String estadoMaterial;
    private final boolean materialAdicional;
    private final String observaciones;

    public LineaIngresoDraft(Integer idDetalleSolicitud, String idMaterial, String nombreMaterial,
                             int cantidad, String estadoMaterial, boolean materialAdicional,
                             String observaciones) {
        this.idDetalleSolicitud = idDetalleSolicitud;
        this.idMaterial = idMaterial;
        this.nombreMaterial = nombreMaterial;
        this.cantidad = cantidad;
        this.estadoMaterial = estadoMaterial;
        this.materialAdicional = materialAdicional;
        this.observaciones = observaciones;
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
}
