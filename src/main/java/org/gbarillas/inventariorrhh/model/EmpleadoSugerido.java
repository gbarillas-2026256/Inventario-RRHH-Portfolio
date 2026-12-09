package org.gbarillas.inventariorrhh.model;

/**
 * Representa los datos de la última visita registrada para un ID de empleado.
 * Proviene de la vista v_ultima_visita_empleado para evitar doble digitación.
 */
public class EmpleadoSugerido {

    private final String empleadoId;
    private final String nombre1;
    private final String nombre2;
    private final String apellido1;
    private final String apellido2;
    private final String ubicacionFisica;
    private final String telefono;

    public EmpleadoSugerido(String empleadoId, String nombre1, String nombre2,
                            String apellido1, String apellido2,
                            String ubicacionFisica, String telefono) {
        this.empleadoId = empleadoId;
        this.nombre1 = nombre1;
        this.nombre2 = nombre2;
        this.apellido1 = apellido1;
        this.apellido2 = apellido2;
        this.ubicacionFisica = ubicacionFisica;
        this.telefono = telefono;
    }

    public String getEmpleadoId() {
        return empleadoId;
    }

    public String getNombre1() {
        return nombre1;
    }

    public String getNombre2() {
        return nombre2;
    }

    public String getApellido1() {
        return apellido1;
    }

    public String getApellido2() {
        return apellido2;
    }

    public String getUbicacionFisica() {
        return ubicacionFisica;
    }

    public String getTelefono() {
        return telefono;
    }
}
