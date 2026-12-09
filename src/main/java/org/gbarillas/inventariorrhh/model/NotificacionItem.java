package org.gbarillas.inventariorrhh.model;

import java.time.LocalDateTime;

/**
 * Notificación auditable generada cuando se solicita la eliminación de un material.
 * Guarda un snapshot de quién la solicitó, su rol, la fecha/hora, el material y
 * el desglose de movimientos, para que el ENCARGADO y el DESARROLLADOR puedan
 * revisarla, confirmar la eliminación definitiva del historial u ocultarla.
 */
public class NotificacionItem {

    private final int idNotificacion;
    private final String tipo;
    private final int idUsuarioElimino;
    private final String usuarioElimino;
    private final String rolUsuarioElimino;
    private final int idPersonaElimino;
    private final String nombrePersonaElimino;
    private final String idMaterialEliminado;
    private final String nombreMaterialEliminado;
    private final String detalle;
    private final String desgloseMovimientos;
    private final boolean historialBorrado;
    private final LocalDateTime fechaHistorialBorrado;
    private final LocalDateTime fechaEvento;
    private final boolean leido;
    private final LocalDateTime fechaLectura;

    public NotificacionItem(
            int idNotificacion,
            String tipo,
            int idUsuarioElimino,
            String usuarioElimino,
            String rolUsuarioElimino,
            int idPersonaElimino,
            String nombrePersonaElimino,
            String idMaterialEliminado,
            String nombreMaterialEliminado,
            String detalle,
            String desgloseMovimientos,
            boolean historialBorrado,
            LocalDateTime fechaHistorialBorrado,
            LocalDateTime fechaEvento,
            boolean leido,
            LocalDateTime fechaLectura
    ) {
        this.idNotificacion = idNotificacion;
        this.tipo = tipo;
        this.idUsuarioElimino = idUsuarioElimino;
        this.usuarioElimino = usuarioElimino;
        this.rolUsuarioElimino = rolUsuarioElimino;
        this.idPersonaElimino = idPersonaElimino;
        this.nombrePersonaElimino = nombrePersonaElimino;
        this.idMaterialEliminado = idMaterialEliminado;
        this.nombreMaterialEliminado = nombreMaterialEliminado;
        this.detalle = detalle;
        this.desgloseMovimientos = desgloseMovimientos;
        this.historialBorrado = historialBorrado;
        this.fechaHistorialBorrado = fechaHistorialBorrado;
        this.fechaEvento = fechaEvento;
        this.leido = leido;
        this.fechaLectura = fechaLectura;
    }

    public int getIdNotificacion() {
        return idNotificacion;
    }

    public String getTipo() {
        return tipo;
    }

    public int getIdUsuarioElimino() {
        return idUsuarioElimino;
    }

    public String getUsuarioElimino() {
        return usuarioElimino;
    }

    public String getRolUsuarioElimino() {
        return rolUsuarioElimino;
    }

    public int getIdPersonaElimino() {
        return idPersonaElimino;
    }

    public String getNombrePersonaElimino() {
        return nombrePersonaElimino;
    }

    public String getIdMaterialEliminado() {
        return idMaterialEliminado;
    }

    public String getNombreMaterialEliminado() {
        return nombreMaterialEliminado;
    }

    public String getDetalle() {
        return detalle;
    }

    public String getDesgloseMovimientos() {
        return desgloseMovimientos;
    }

    public boolean isHistorialBorrado() {
        return historialBorrado;
    }

    public LocalDateTime getFechaHistorialBorrado() {
        return fechaHistorialBorrado;
    }

    public LocalDateTime getFechaEvento() {
        return fechaEvento;
    }

    public boolean isLeido() {
        return leido;
    }

    public LocalDateTime getFechaLectura() {
        return fechaLectura;
    }
}
