package org.gbarillas.inventariorrhh.model;

/** Linea temporal mientras se arma una solicitud en pantalla. */
public class LineaSolicitudDraft {

    private final String idMaterial;
    private final String nombreMaterial;
    private final int cantidad;
    private final String marca;

    public LineaSolicitudDraft(String idMaterial, String nombreMaterial, int cantidad, String marca) {
        this.idMaterial = idMaterial;
        this.nombreMaterial = nombreMaterial;
        this.cantidad = cantidad;
        this.marca = marca;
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

    public String getMarca() {
        return marca;
    }
}
