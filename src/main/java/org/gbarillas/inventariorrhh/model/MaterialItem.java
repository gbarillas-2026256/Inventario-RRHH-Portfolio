package org.gbarillas.inventariorrhh.model;

import java.math.BigDecimal;

/**
 * Representa un material del catálogo disponible para entrega o movimiento.
 */
public class MaterialItem {

    private final String idMaterial;
    private final String nombreMaterial;
    private final int stock;
    private final boolean esCarnet;
    private final BigDecimal precioMaterial;
    private final boolean activo;

    public MaterialItem(String idMaterial, String nombreMaterial, int stock, boolean esCarnet) {
        this(idMaterial, nombreMaterial, stock, esCarnet, null, true);
    }

    public MaterialItem(String idMaterial, String nombreMaterial, int stock, boolean esCarnet,
                        BigDecimal precioMaterial, boolean activo) {
        this.idMaterial = idMaterial;
        this.nombreMaterial = nombreMaterial;
        this.stock = stock;
        this.esCarnet = esCarnet;
        this.precioMaterial = precioMaterial;
        this.activo = activo;
    }

    public String getIdMaterial() {
        return idMaterial;
    }

    public String getNombreMaterial() {
        return nombreMaterial;
    }

    public int getStock() {
        return stock;
    }

    public boolean isEsCarnet() {
        return esCarnet;
    }

    public BigDecimal getPrecioMaterial() {
        return precioMaterial;
    }

    public boolean isActivo() {
        return activo;
    }

    @Override
    public String toString() {
        String tipo = esCarnet ? "[CARNÉ] " : "";
        return "%s%s (Stock: %d)".formatted(tipo, nombreMaterial, stock);
    }
}
