package org.gbarillas.inventariorrhh.security;

import org.gbarillas.inventariorrhh.model.ShiftAttendant;
import org.gbarillas.inventariorrhh.model.UserSession;

/**
 * Singleton que mantiene el estado de la sesión activa de la aplicación.
 *
 * ¿Por qué un singleton?
 * - En una app de escritorio JavaFX, hay UN usuario a la vez.
 * - Todos los controllers necesitan saber quién está logueado y quién
 *   atiende el turno. En lugar de pasar esos objetos por constructor
 *   a cada controller (que JavaFX no permite fácilmente con FXML),
 *   usamos un punto de acceso global.
 *
 * Flujo:
 *   1. LoginController llama Sesion.get().setUserSession(...)
 *   2. TurnoController llama Sesion.get().setShiftAttendant(...)
 *   3. Cualquier controller consulta Sesion.get().getUserSession()
 *   4. Al cerrar sesión: Sesion.get().clear()
 */
public final class Sesion {

    // La única instancia — se crea cuando se carga la clase
    private static final Sesion INSTANCE = new Sesion();

    private UserSession userSession;
    private ShiftAttendant shiftAttendant;

    // Constructor privado: nadie más puede crear instancias
    private Sesion() {
    }

    /**
     * Devuelve la instancia global de la sesión.
     */
    public static Sesion get() {
        return INSTANCE;
    }

    // ── UserSession (usuario logueado) ──────────────────────────────────

    public void setUserSession(UserSession userSession) {
        this.userSession = userSession;
    }

    public UserSession getUserSession() {
        return userSession;
    }

    /**
     * @return true si hay un usuario logueado
     */
    public boolean isLoggedIn() {
        return userSession != null;
    }

    // ── ShiftAttendant (persona que atiende el turno) ───────────────────

    public void setShiftAttendant(ShiftAttendant shiftAttendant) {
        this.shiftAttendant = shiftAttendant;
    }

    public ShiftAttendant getShiftAttendant() {
        return shiftAttendant;
    }

    // ── Limpiar sesión (logout) ─────────────────────────────────────────

    /**
     * Limpia toda la sesión. Se llama al cerrar sesión para que
     * el próximo login empiece limpio.
     */
    public void clear() {
        this.userSession = null;
        this.shiftAttendant = null;
    }
}
