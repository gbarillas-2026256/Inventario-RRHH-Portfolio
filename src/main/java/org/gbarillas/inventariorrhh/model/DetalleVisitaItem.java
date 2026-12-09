package org.gbarillas.inventariorrhh.model;

/**
 * Representa una línea agregada al despacho de la visita.
 * Puede ser un consumible regular o una emisión de carnet de identificación.
 */
public class DetalleVisitaItem {

    private final String idMaterial;
    private final String nombreMaterial;
    private final String categoria; // "Consumible" o "Carné"
    private final String operacionMotivo; // "Entrega", "Devolución", "Reposición", "Nuevo", etc.
    private final TipoMovimiento tipoMovimiento; // Para MySQL (ENTREGA, DEVOLUCION_EMPLEADO, EXTRAVIO)
    private final int cantidad;
    private final boolean esCarnet;
    private final String codigoCarnet;
    private final Integer idPersonaImpresion;
    private final String nombrePersonaImpresion;
    private final String numeroDenuncia;
    private final String observaciones;

    public DetalleVisitaItem(String idMaterial, String nombreMaterial, String categoria,
                             String operacionMotivo, TipoMovimiento tipoMovimiento,
                             int cantidad, boolean esCarnet, String codigoCarnet,
                             Integer idPersonaImpresion, String nombrePersonaImpresion,
                             String numeroDenuncia, String observaciones) {
        this.idMaterial = idMaterial;
        this.nombreMaterial = nombreMaterial;
        this.categoria = categoria;
        this.operacionMotivo = operacionMotivo;
        this.tipoMovimiento = tipoMovimiento;
        this.cantidad = cantidad;
        this.esCarnet = esCarnet;
        this.codigoCarnet = codigoCarnet;
        this.idPersonaImpresion = idPersonaImpresion;
        this.nombrePersonaImpresion = nombrePersonaImpresion;
        this.numeroDenuncia = numeroDenuncia;
        this.observaciones = observaciones;
    }

    public String getIdMaterial() {
        return idMaterial;
    }

    public String getNombreMaterial() {
        return nombreMaterial;
    }

    public String getCategoria() {
        return categoria;
    }

    public String getOperacionMotivo() {
        return operacionMotivo;
    }

    public TipoMovimiento getTipoMovimiento() {
        return tipoMovimiento;
    }

    public int getCantidad() {
        return cantidad;
    }

    public boolean isEsCarnet() {
        return esCarnet;
    }

    public String getCodigoCarnet() {
        return codigoCarnet;
    }

    public Integer getIdPersonaImpresion() {
        return idPersonaImpresion;
    }

    public String getNombrePersonaImpresion() {
        return nombrePersonaImpresion;
    }

    public String getNumeroDenuncia() {
        return numeroDenuncia;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public String getDetalleTexto() {
        if (esCarnet) {
            String cod = codigoCarnet != null ? "Cód: " + codigoCarnet : "";
            String imp = nombrePersonaImpresion != null ? " | Impreso: " + nombrePersonaImpresion : "";
            String den = (numeroDenuncia != null && !numeroDenuncia.isBlank()) ? " | Denuncia: " + numeroDenuncia : "";
            return cod + imp + den;
        } else {
            return (numeroDenuncia != null && !numeroDenuncia.isBlank()) ? "Denuncia: " + numeroDenuncia : "Regular";
        }
    }
}
