package org.gbarillas.inventariorrhh.util;

import java.net.URL;
import java.util.List;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javafx.scene.Scene;
import javafx.scene.control.DialogPane;
import javafx.stage.Window;

/**
 * Administra el tema visual (claro/oscuro) de la aplicación.
 *
 * Decisiones:
 * - La preferencia se guarda en java.util.prefs.Preferences, en el nodo
 *   org/gbarillas/inventariorrhh. En Windows eso queda en:
 *   HKCU\Software\JavaSoft\Prefs\org\gbarillas\inventariorrhh
 * - app.css sigue siendo la hoja base (tema claro). dark-theme.css se
 *   agrega al final de la Scene cuando el tema oscuro está activo.
 * - El cambio se aplica en caliente a todas las ventanas abiertas.
 */
public final class ThemeManager {

    private static final Preferences PREFS =
            Preferences.userRoot().node("org/gbarillas/inventariorrhh");

    private static final String KEY_THEME = "app.theme";
    private static final String THEME_DARK = "dark";
    private static final String THEME_LIGHT = "light";

    private static final String BASE_CSS =
            "/org/gbarillas/inventariorrhh/styles/app.css";
    private static final String DARK_CSS =
            "/org/gbarillas/inventariorrhh/styles/dark-theme.css";

    private ThemeManager() {
    }

    /**
     * @return true si el tema oscuro está activo.
     */
    public static boolean isDark() {
        return THEME_DARK.equalsIgnoreCase(PREFS.get(KEY_THEME, THEME_LIGHT));
    }

    /**
     * Guarda la preferencia del tema y fuerza la escritura en el registro.
     */
    public static void setDark(boolean dark) {
        PREFS.put(KEY_THEME, dark ? THEME_DARK : THEME_LIGHT);
        try {
            PREFS.flush();
        } catch (BackingStoreException ignored) {
            // Si el registro no está disponible, el tema sigue funcionando
            // durante la sesión actual; solo no persistirá.
        }
    }

    /**
     * Aplica el tema a una Scene: garantiza app.css y agrega o quita
     * dark-theme.css según la preferencia. Si el root es un DialogPane,
     * también aplica las hojas al propio panel (necesario para diálogos).
     */
    public static void applyTheme(Scene scene) {
        if (scene == null) {
            return;
        }
        ensureBaseCss(scene.getStylesheets());
        applyDarkOverride(scene.getStylesheets());

        if (scene.getRoot() instanceof DialogPane pane) {
            ensureBaseCss(pane.getStylesheets());
            applyDarkOverride(pane.getStylesheets());
        }
    }

    /**
     * Aplica app.css y el tema a un DialogPane antes de mostrarlo.
     */
    public static void applyTheme(DialogPane pane) {
        if (pane == null) {
            return;
        }
        ensureBaseCss(pane.getStylesheets());
        applyDarkOverride(pane.getStylesheets());
    }

    /**
     * Aplica únicamente el override oscuro. Se usa en alertas que ya
     * tienen su propia hoja institucional (AlertStyles.css).
     */
    public static void applyDarkTheme(DialogPane pane) {
        if (pane != null) {
            applyDarkOverride(pane.getStylesheets());
        }
    }

    /**
     * Recorre todas las ventanas abiertas y actualiza su Scene. Se llama
     * cuando el usuario cambia el tema desde Configuraciones.
     */
    public static void refreshOpenWindows() {
        for (Window window : Window.getWindows()) {
            Scene scene = window.getScene();
            if (scene != null) {
                applyTheme(scene);
            }
        }
    }

    private static void ensureBaseCss(List<String> sheets) {
        String base = url(BASE_CSS);
        if (base != null && !sheets.contains(base)) {
            sheets.add(base);
        }
    }

    private static void applyDarkOverride(List<String> sheets) {
        String dark = url(DARK_CSS);
        if (dark == null) {
            return;
        }
        // Se quita y se vuelve a agregar al final para que sus reglas
        // tengan prioridad sobre app.css (misma especificidad).
        sheets.removeIf(dark::equals);
        if (isDark()) {
            sheets.add(dark);
        }
    }

    private static String url(String resource) {
        URL url = ThemeManager.class.getResource(resource);
        return url == null ? null : url.toExternalForm();
    }
}
