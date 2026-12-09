package org.gbarillas.inventariorrhh.controller;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.junit.jupiter.api.Test;

/**
 * Pruebas de la política de acceso al panel de respaldo local.
 */
public class SettingsControllerPolicyTest {

    private UserSession s(String username, Role role, boolean masked) {
        return new UserSession(1, username, role, 1, "Persona de prueba", masked);
    }

    @Test
    public void testRespaldoVisibleParaRolesPermitidosInclusoEnModoPrueba() {
        assertTrue(SettingsController.permiteConfigurarRespaldo(
                s("Tester_TxT", Role.DEVELOPER, true)));
        assertTrue(SettingsController.permiteConfigurarRespaldo(
                s("Tester_Manager", Role.MANAGER, true)));
        assertTrue(SettingsController.permiteConfigurarRespaldo(
                s("lucy.morales", Role.DEVELOPER, false)));
        assertTrue(SettingsController.permiteConfigurarRespaldo(
                s("encargado.rrhh", Role.MANAGER, false)));
    }

    @Test
    public void testRespaldoOcultoParaOperadoresYSinSesion() {
        assertFalse(SettingsController.permiteConfigurarRespaldo(
                s("Tester_Operador", Role.OPERATOR, true)));
        assertFalse(SettingsController.permiteConfigurarRespaldo(
                s("operador.rrhh", Role.OPERATOR, false)));
        assertFalse(SettingsController.permiteConfigurarRespaldo(null));
    }
}
