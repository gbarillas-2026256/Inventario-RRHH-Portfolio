package org.gbarillas.inventariorrhh.model;

import java.time.LocalDateTime;

/**
 * Resumen de una visita registrada. Viene de sp_buscar_visitas.
 */
public class VisitaResumen {

    private final int idVisita;
    private final LocalDateTime fechaVisita;
    private final String empleadoId;
    private final String renglon;
    private final String nombre1;
    private final String nombre2;
    private final String apellido1;
    private final String apellido2;
    private final String ubicacionFisica;
    private final String telefono;
    private final String atendio;
    private final boolean tieneComprobante;
    private final String codigosCarnet;

    public VisitaResumen(int idVisita, LocalDateTime fechaVisita, String empleadoId,
                         String renglon, String nombre1, String nombre2,
                         String apellido1, String apellido2,
                         String ubicacionFisica, String telefono,
                         String atendio, boolean tieneComprobante,
                         String codigosCarnet) {
        this.idVisita = idVisita;
        this.fechaVisita = fechaVisita;
        this.empleadoId = empleadoId;
        this.renglon = renglon;
        this.nombre1 = nombre1;
        this.nombre2 = nombre2;
        this.apellido1 = apellido1;
        this.apellido2 = apellido2;
        this.ubicacionFisica = ubicacionFisica;
        this.telefono = telefono;
        this.atendio = atendio;
        this.tieneComprobante = tieneComprobante;
        this.codigosCarnet = codigosCarnet;
    }

    public int getIdVisita() { return idVisita; }
    public LocalDateTime getFechaVisita() { return fechaVisita; }
    public String getEmpleadoId() { return empleadoId; }
    public String getRenglon() { return renglon; }
    public String getNombre1() { return nombre1; }
    public String getNombre2() { return nombre2; }
    public String getApellido1() { return apellido1; }
    public String getApellido2() { return apellido2; }
    public String getUbicacionFisica() { return ubicacionFisica; }
    public String getTelefono() { return telefono; }
    public String getAtendio() { return atendio; }
    public boolean isTieneComprobante() { return tieneComprobante; }
    public String getCodigosCarnet() { return codigosCarnet; }

    public String getNombreCompleto() {
        StringBuilder sb = new StringBuilder();
        sb.append(nombre1);
        if (nombre2 != null && !nombre2.isBlank()) sb.append(" ").append(nombre2);
        sb.append(" ").append(apellido1);
        if (apellido2 != null && !apellido2.isBlank()) sb.append(" ").append(apellido2);
        return sb.toString();
    }
}
