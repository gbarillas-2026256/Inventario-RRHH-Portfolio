package org.gbarillas.inventariorrhh.model;

/**
 * Tipos de movimiento permitidos dentro del detalle de una visita.
 */
public enum TipoMovimiento {
    ENTREGA("ENTREGA", "Entrega regular"),
    EXTRAVIO("EXTRAVIO", "Reposición por extravío (requiere denuncia)"),
    DEVOLUCION_EMPLEADO("DEVOLUCION_EMPLEADO", "Devolución de empleado al inventario");

    private final String dbValue;
    private final String displayValue;

    TipoMovimiento(String dbValue, String displayValue) {
        this.dbValue = dbValue;
        this.displayValue = displayValue;
    }

    public String getDbValue() {
        return dbValue;
    }

    public String getDisplayValue() {
        return displayValue;
    }

    @Override
    public String toString() {
        return displayValue;
    }
}
