package org.gbarillas.inventariorrhh.security;

import at.favre.lib.crypto.bcrypt.BCrypt;

/**
 * Encapsula el hash y la verificación de contraseñas con BCrypt.
 *
 * ¿Por qué una clase aparte y no llamar BCrypt directamente en LoginService?
 * 1. Si un día cambiamos la librería (o el costo), solo tocamos ESTE archivo.
 * 2. Es más fácil de probar: podés llamar hash() y verify() en un main temporal.
 * 3. El costo (12) queda en un solo lugar, no regado por el código.
 *
 * Costo 12 = ~250 ms por hash en hardware promedio. Es el mínimo aceptable
 * para producción según OWASP. MySQL valida que el hash tenga costo >= 12.
 */
public final class PasswordHasher {

    private static final int COST = 12;

    /**
     * Genera un hash BCrypt a partir de la contraseña en texto plano.
     *
     * @param plainPassword contraseña tal como la escribe el usuario
     * @return string BCrypt con costo, sal y hash (60 caracteres)
     */
    public String hash(String plainPassword) {
        return BCrypt.withDefaults().hashToString(COST, plainPassword.toCharArray());
    }

    /**
     * Verifica si la contraseña en texto plano coincide con el hash almacenado.
     *
     * @param plainPassword lo que el usuario escribió en el campo de login
     * @param storedHash    el hash BCrypt que vino de MySQL (vía sp_obtener_credenciales)
     * @return true si coinciden, false si no
     */
    public boolean verify(String plainPassword, String storedHash) {
        if (plainPassword == null || storedHash == null || storedHash.isBlank()) {
            return false;
        }
        BCrypt.Result result = BCrypt.verifyer().verify(plainPassword.toCharArray(), storedHash);
        return result.verified;
    }
}
