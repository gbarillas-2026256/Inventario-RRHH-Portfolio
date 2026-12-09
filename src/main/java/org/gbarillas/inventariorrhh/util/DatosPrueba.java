package org.gbarillas.inventariorrhh.util;

import java.math.BigDecimal;
import java.util.List;
import org.gbarillas.inventariorrhh.model.UserSession;

/**
 * Utilidades centralizadas para el modo de prueba (cuentas Tester_*).
 *
 * <p>La cuenta publica de demostracion puede abrir todas las pantallas y usar
 * las funciones de escritura, pero no debe revelar los datos que ya existen en
 * la instalacion: bienes, reportes, usuarios, credenciales, materiales, visitas,
 * compras, ausencias, notificaciones, precios, cantidades, totales, fechas,
 * identificadores ni exportaciones. Los servicios devuelven listas vacias y las
 * pantallas muestran los valores numericos como {@code ****} o {@code Q ****}.</p>
 */
public final class DatosPrueba {

    /** Mascara para cualquier valor numerico, conteo o identificador. */
    public static final String MASCARA = "****";

    /** Mascara para valores monetarios. */
    public static final String MONEDA_MASCARA = "Q " + MASCARA;

    /** Texto para un valor ausente en una sesion normal. */
    public static final String SIN_DATOS = "—";

    /** Mensaje generico para tablas vacias en modo de prueba. */
    public static final String TEXTO_DATOS_OCULTOS =
            "Los datos no están disponibles en el modo de prueba.";

    /** Mensaje generico para bloquear exportaciones en modo de prueba. */
    public static final String TEXTO_EXPORTACION_BLOQUEADA =
            "Las exportaciones no están disponibles en el modo de prueba.";

    private DatosPrueba() {
    }

    /** @return true si la sesion debe ocultar los datos existentes. */
    public static boolean ocultar(UserSession session) {
        return session != null && session.isMasked();
    }

    /** Devuelve una lista vacia para sesiones de prueba y la original en caso contrario. */
    public static <T> List<T> vaciar(List<T> lista, UserSession session) {
        if (ocultar(session)) {
            return List.of();
        }
        return lista != null ? lista : List.of();
    }

    /** Enmascara un texto (codigo, nombre, fecha, identificador) para sesiones de prueba. */
    public static String texto(String valor, UserSession session) {
        if (ocultar(session)) {
            return MASCARA;
        }
        return valor == null || valor.isBlank() ? SIN_DATOS : valor;
    }

    /** Enmascara un numero (conteo, cantidad, stock, ID) para sesiones de prueba. */
    public static String numero(Number valor, UserSession session) {
        if (ocultar(session)) {
            return MASCARA;
        }
        return valor == null ? SIN_DATOS : String.valueOf(valor);
    }

    /** Enmascara un valor monetario para sesiones de prueba. */
    public static String moneda(BigDecimal valor, UserSession session) {
        if (ocultar(session)) {
            return MONEDA_MASCARA;
        }
        return Moneda.formatear(valor);
    }

    /** Sufijo para encabezados de pantalla en modo de prueba. */
    public static String sufijoModoPrueba(UserSession session) {
        return ocultar(session) ? " · MODO DE PRUEBA" : "";
    }
}
