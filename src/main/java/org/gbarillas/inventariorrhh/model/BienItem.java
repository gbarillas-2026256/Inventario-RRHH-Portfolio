package org.gbarillas.inventariorrhh.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Representa un bien patrimonial del resguardo de Recursos Humanos.
 * Proviene de la vista v_bienes_estado.
 */
public class BienItem {

    private final String noBien;
    private final String denominacion;
    private final String descripcion;
    private final String noSerie;
    private final BigDecimal valor;
    private final String verificacion;      // PENDIENTE, ENCONTRADO, FALTANTE
    private final String estadoFisico;      // EN_CAJA, BUEN_ESTADO, REGULAR, MAL_ESTADO, null
    private final LocalDateTime fechaVerificacion;
    private final String observaciones;
    private final Integer idReporte;

    public BienItem(String noBien, String denominacion, String descripcion, String noSerie,
                    BigDecimal valor, String verificacion, String estadoFisico,
                    LocalDateTime fechaVerificacion, String observaciones, Integer idReporte) {
        this.noBien = noBien;
        this.denominacion = denominacion;
        this.descripcion = descripcion;
        this.noSerie = noSerie;
        this.valor = valor;
        this.verificacion = verificacion;
        this.estadoFisico = estadoFisico;
        this.fechaVerificacion = fechaVerificacion;
        this.observaciones = observaciones;
        this.idReporte = idReporte;
    }

    public String getNoBien() {
        return noBien;
    }

    public String getDenominacion() {
        return denominacion;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getNoSerie() {
        return noSerie != null && !noSerie.isBlank() ? noSerie : "S/S";
    }

    public BigDecimal getValor() {
        return valor;
    }

    public String getVerificacion() {
        return verificacion != null ? verificacion : "PENDIENTE";
    }

    public String getEstadoFisico() {
        return estadoFisico != null ? estadoFisico : "—";
    }

    public LocalDateTime getFechaVerificacion() {
        return fechaVerificacion;
    }

    public String getObservaciones() {
        return observaciones != null ? observaciones : "";
    }

    public Integer getIdReporte() {
        return idReporte;
    }
}
