package org.gbarillas.inventariorrhh.model;

/**
 * Representa una persona del catálogo de atención en ventanilla (personal_atencion).
 */
public class PersonalAtencionItem {

    private final int idPersona;
    private final String nombreCompleto;
    private final boolean activo;
    private final boolean tieneCuentaActiva;

    public PersonalAtencionItem(int idPersona, String nombreCompleto, boolean activo, boolean tieneCuentaActiva) {
        this.idPersona = idPersona;
        this.nombreCompleto = nombreCompleto;
        this.activo = activo;
        this.tieneCuentaActiva = tieneCuentaActiva;
    }

    public int getIdPersona() { return idPersona; }
    public String getNombreCompleto() { return nombreCompleto; }
    public boolean isActivo() { return activo; }
    public boolean isTieneCuentaActiva() { return tieneCuentaActiva; }

    public String getEstadoDescripcion() {
        return activo ? "Activo" : "Inactivo";
    }

    public String getCuentaDescripcion() {
        return tieneCuentaActiva ? "Sí (Con usuario)" : "No (Solo ventanilla)";
    }
}
