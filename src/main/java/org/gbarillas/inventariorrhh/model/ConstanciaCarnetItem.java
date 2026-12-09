package org.gbarillas.inventariorrhh.model;

/**
 * Representa una fila de la constancia mensual de entrega de carnets.
 * Proviene del procedimiento sp_listar_constancia_carnets(p_mes, p_renglon).
 */
public class ConstanciaCarnetItem {

    private final int numero;
    private final String empleadoId;
    private final String apellido1;
    private final String apellido2;
    private final String nombres;
    private final String tarjeta;

    public ConstanciaCarnetItem(int numero, String empleadoId, String apellido1,
                                String apellido2, String nombres, String tarjeta) {
        this.numero = numero;
        this.empleadoId = empleadoId;
        this.apellido1 = apellido1;
        this.apellido2 = apellido2;
        this.nombres = nombres;
        this.tarjeta = tarjeta;
    }

    public int getNumero() {
        return numero;
    }

    public String getEmpleadoId() {
        return empleadoId;
    }

    public String getApellido1() {
        return apellido1;
    }

    public String getApellido2() {
        return apellido2;
    }

    public String getNombres() {
        return nombres;
    }

    public String getTarjeta() {
        return tarjeta;
    }

    public String getNombreCompleto() {
        StringBuilder sb = new StringBuilder();
        if (apellido1 != null) sb.append(apellido1);
        if (apellido2 != null && !apellido2.isBlank()) sb.append(" ").append(apellido2);
        if (nombres != null && !nombres.isBlank()) sb.append(", ").append(nombres);
        return sb.toString();
    }
}
