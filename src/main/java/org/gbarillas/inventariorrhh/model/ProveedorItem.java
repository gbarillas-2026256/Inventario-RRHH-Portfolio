package org.gbarillas.inventariorrhh.model;

import java.time.LocalDateTime;

/** Proveedor registrado para solicitudes, ingresos y devoluciones. */
public class ProveedorItem {

    private final int idProveedor;
    private final String nombre;
    private final String contacto;
    private final String telefono;
    private final String correo;
    private final String direccion;
    private final boolean activo;
    private final LocalDateTime fechaCreacion;

    public ProveedorItem(int idProveedor, String nombre, String contacto, String telefono,
                         String correo, String direccion, boolean activo, LocalDateTime fechaCreacion) {
        this.idProveedor = idProveedor;
        this.nombre = nombre;
        this.contacto = contacto;
        this.telefono = telefono;
        this.correo = correo;
        this.direccion = direccion;
        this.activo = activo;
        this.fechaCreacion = fechaCreacion;
    }

    public int getIdProveedor() {
        return idProveedor;
    }

    public String getNombre() {
        return nombre;
    }

    public String getContacto() {
        return contacto;
    }

    public String getTelefono() {
        return telefono;
    }

    public String getCorreo() {
        return correo;
    }

    public String getDireccion() {
        return direccion;
    }

    public boolean isActivo() {
        return activo;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    @Override
    public String toString() {
        return nombre;
    }
}
