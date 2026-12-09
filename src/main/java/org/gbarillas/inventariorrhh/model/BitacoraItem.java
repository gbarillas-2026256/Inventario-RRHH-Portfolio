package org.gbarillas.inventariorrhh.model;

import java.time.LocalDateTime;

/** Registro inmutable de auditoria. */
public class BitacoraItem {

    private final long idBitacora;
    private final LocalDateTime fecha;
    private final int idUsuario;
    private final String usuario;
    private final Integer idPersona;
    private final String nombrePersona;
    private final String modulo;
    private final String accion;
    private final String entidad;
    private final String idEntidad;
    private final String detalle;
    private final String resultado;

    public BitacoraItem(long idBitacora, LocalDateTime fecha, int idUsuario, String usuario,
                        Integer idPersona, String nombrePersona, String modulo, String accion,
                        String entidad, String idEntidad, String detalle, String resultado) {
        this.idBitacora = idBitacora;
        this.fecha = fecha;
        this.idUsuario = idUsuario;
        this.usuario = usuario;
        this.idPersona = idPersona;
        this.nombrePersona = nombrePersona;
        this.modulo = modulo;
        this.accion = accion;
        this.entidad = entidad;
        this.idEntidad = idEntidad;
        this.detalle = detalle;
        this.resultado = resultado;
    }

    public long getIdBitacora() {
        return idBitacora;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }

    public int getIdUsuario() {
        return idUsuario;
    }

    public String getUsuario() {
        return usuario;
    }

    public Integer getIdPersona() {
        return idPersona;
    }

    public String getNombrePersona() {
        return nombrePersona;
    }

    public String getModulo() {
        return modulo;
    }

    public String getAccion() {
        return accion;
    }

    public String getEntidad() {
        return entidad;
    }

    public String getIdEntidad() {
        return idEntidad;
    }

    public String getDetalle() {
        return detalle;
    }

    public String getResultado() {
        return resultado;
    }
}
