package org.gbarillas.inventariorrhh.util;

import java.math.BigDecimal;
import org.gbarillas.inventariorrhh.model.UserSession;

/**
 * Utilidades de formateo y enmascarado de valores monetarios.
 *
 * Las cuentas de prueba (rol TESTER) pueden abrir todas las funciones de la
 * aplicacion con permisos de MANAGER/DEVELOPER, pero deben ver los precios y
 * valores numericos con datos que no sean los reales: se muestran enmascarados
 * (por ejemplo, "Q ****") para no revelar el catalogo real ni el valor total del
 * resguardo de bienes patrimoniales.
 */
public final class Moneda {

    private static final String VALOR_ENMASCARADO = "****";

    private Moneda() {
    }

    public static boolean estaEnmascarado(UserSession session) {
        return session != null && session.isMasked();
    }

    public static String formatear(BigDecimal valor, boolean enmascarado) {
        if (valor == null) {
            return "—";
        }
        if (enmascarado) {
            return "Q " + VALOR_ENMASCARADO;
        }
        return "Q " + valor.toPlainString();
    }

    public static String formatear(BigDecimal valor) {
        return formatear(valor, false);
    }
}
