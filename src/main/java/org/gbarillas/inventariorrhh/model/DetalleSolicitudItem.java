package org.gbarillas.inventariorrhh.model;

/** Linea de una solicitud de compra con su avance de recepcion. */
public class DetalleSolicitudItem {

    private final int idDetalle;
    private final int idSolicitud;
    private final String idMaterial;
    private final String nombreMaterial;
    private final int cantidadSolicitada;
    private final String marca;
    private final int cantidadRecibida;
    private final int cantidadPendiente;

    public DetalleSolicitudItem(int idDetalle, int idSolicitud, String idMaterial,
                                String nombreMaterial, int cantidadSolicitada, String marca,
                                int cantidadRecibida, int cantidadPendiente) {
        this.idDetalle = idDetalle;
        this.idSolicitud = idSolicitud;
        this.idMaterial = idMaterial;
        this.nombreMaterial = nombreMaterial;
        this.cantidadSolicitada = cantidadSolicitada;
        this.marca = marca;
        this.cantidadRecibida = cantidadRecibida;
        this.cantidadPendiente = cantidadPendiente;
    }

    public int getIdDetalle() {
        return idDetalle;
    }

    public int getIdSolicitud() {
        return idSolicitud;
    }

    public String getIdMaterial() {
        return idMaterial;
    }

    public String getNombreMaterial() {
        return nombreMaterial;
    }

    public int getCantidadSolicitada() {
        return cantidadSolicitada;
    }

    public String getMarca() {
        return marca;
    }

    public int getCantidadRecibida() {
        return cantidadRecibida;
    }

    public int getCantidadPendiente() {
        return cantidadPendiente;
    }
}
