package org.gbarillas.inventariorrhh.model;

/**
 * Representa una fila del balance de inventario mensual.
 * Proviene del procedimiento sp_listar_inventario_mensual(p_mes).
 */
public class InventarioMensualItem {

    private final int numero;
    private final String codigo;
    private final String material;
    private final int saldoInicial;
    private final int entradas;
    private final int salidas;
    private final int saldoFinal;

    public InventarioMensualItem(int numero, String codigo, String material,
                                 int saldoInicial, int entradas, int salidas, int saldoFinal) {
        this.numero = numero;
        this.codigo = codigo;
        this.material = material;
        this.saldoInicial = saldoInicial;
        this.entradas = entradas;
        this.salidas = salidas;
        this.saldoFinal = saldoFinal;
    }

    public int getNumero() {
        return numero;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getMaterial() {
        return material;
    }

    public int getSaldoInicial() {
        return saldoInicial;
    }

    public int getEntradas() {
        return entradas;
    }

    public int getSalidas() {
        return salidas;
    }

    public int getSaldoFinal() {
        return saldoFinal;
    }
}
