package org.gbarillas.inventariorrhh.model;

import java.time.LocalDateTime;

/**
 * Representa una transición de estado en la auditoría de un reporte.
 * Proviene del procedimiento sp_listar_historial_reporte.
 */
public class HistorialEstadoItem {

    private final int idHistorial;
    private final int idReporte;
    private final String estadoAnterior;
    private final String estadoNuevo;
    private final String comentario;
    private final LocalDateTime fechaCambio;
    private final String usuario;
    private final String rolUsuario;
    private final String nombreUsuario;

    public HistorialEstadoItem(int idHistorial, int idReporte, String estadoAnterior,
                               String estadoNuevo, String comentario, LocalDateTime fechaCambio,
                               String usuario, String rolUsuario, String nombreUsuario) {
        this.idHistorial = idHistorial;
        this.idReporte = idReporte;
        this.estadoAnterior = estadoAnterior;
        this.estadoNuevo = estadoNuevo;
        this.comentario = comentario;
        this.fechaCambio = fechaCambio;
        this.usuario = usuario;
        this.rolUsuario = rolUsuario;
        this.nombreUsuario = nombreUsuario;
    }

    public int getIdHistorial() {
        return idHistorial;
    }

    public int getIdReporte() {
        return idReporte;
    }

    public String getEstadoAnterior() {
        return estadoAnterior != null ? estadoAnterior : "INICIAL";
    }

    public String getEstadoNuevo() {
        return estadoNuevo;
    }

    public String getComentario() {
        return comentario != null ? comentario : "";
    }

    public LocalDateTime getFechaCambio() {
        return fechaCambio;
    }

    public String getUsuario() {
        return usuario;
    }

    public String getRolUsuario() {
        return rolUsuario;
    }

    public String getNombreUsuario() {
        return nombreUsuario != null && !nombreUsuario.isBlank() ? nombreUsuario : usuario;
    }

    public String getTransicionTexto() {
        if (estadoAnterior == null) {
            return "Creación → " + estadoNuevo;
        }
        return estadoAnterior + " → " + estadoNuevo;
    }
}
