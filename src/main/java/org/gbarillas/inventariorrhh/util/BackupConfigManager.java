package org.gbarillas.inventariorrhh.util;

import java.util.Locale;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Administra la frecuencia del respaldo automático local de este equipo.
 *
 * Valores válidos: daily, weekly, monthly y none.
 * La preferencia se guarda en el mismo nodo que el tema:
 * HKCU\Software\JavaSoft\Prefs\org\gbarillas\inventariorrhh
 *
 * El script backup_mysql84.ps1 lee esa misma clave del registro para
 * decidir si debe crear el respaldo.
 */
public final class BackupConfigManager {

    public static final String DAILY = "daily";
    public static final String WEEKLY = "weekly";
    public static final String MONTHLY = "monthly";
    public static final String NONE = "none";

    private static final Preferences PREFS =
            Preferences.userRoot().node("org/gbarillas/inventariorrhh");
    private static final String KEY_FREQUENCY = "backup.frequency";

    private BackupConfigManager() {
    }

    /**
     * @return daily, weekly, monthly o none. Nunca devuelve null.
     */
    public static String getFrequency() {
        return normalizar(PREFS.get(KEY_FREQUENCY, DAILY));
    }

    /**
     * Guarda la frecuencia y fuerza la escritura en el registro para que
     * el script de PowerShell la vea de inmediato.
     */
    public static void setFrequency(String frequency) {
        PREFS.put(KEY_FREQUENCY, normalizar(frequency));
        try {
            PREFS.flush();
        } catch (BackingStoreException ignored) {
            // Sin registro disponible, la selección se mantiene en memoria
            // durante la sesión, pero el script no la verá.
        }
    }

    /**
     * Texto para mostrar en la interfaz.
     */
    public static String etiqueta(String frequency) {
        return switch (normalizar(frequency)) {
            case WEEKLY -> "Semanal (viernes)";
            case MONTHLY -> "Mensual (último día hábil)";
            case NONE -> "Sin respaldo";
            default -> "Diario";
        };
    }

    private static String normalizar(String value) {
        if (value == null) {
            return DAILY;
        }
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case WEEKLY -> WEEKLY;
            case MONTHLY -> MONTHLY;
            case NONE -> NONE;
            default -> DAILY;
        };
    }
}
