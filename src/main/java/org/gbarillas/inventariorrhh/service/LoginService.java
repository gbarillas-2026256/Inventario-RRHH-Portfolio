package org.gbarillas.inventariorrhh.service;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.Credentials;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.repository.UserRepository;
import org.gbarillas.inventariorrhh.security.PasswordHasher;

/**
 * Lógica de negocio del inicio de sesión.
 *
 * Flujo:
 *   1. Validar que usuario y contraseña no estén vacíos.
 *   2. Buscar credenciales en MySQL (sp_obtener_credenciales).
 *   3. Verificar el hash BCrypt en Java (NO en MySQL).
 *   4. Construir y devolver un UserSession.
 *
 * Esta clase NO toca la interfaz gráfica. El Controller la llama y decide
 * qué mostrar según el resultado.
 */
public class LoginService {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;

    public LoginService(Db db, PasswordHasher passwordHasher) {
        this.userRepository = new UserRepository(db);
        this.passwordHasher = passwordHasher;
    }

    /**
     * Intenta autenticar al usuario.
     *
     * @param username nombre de usuario (lo que se escribe en el campo de texto)
     * @param password contraseña en texto plano
     * @return UserSession con los datos del usuario autenticado
     * @throws LoginException si las credenciales son inválidas o hay campos vacíos
     * @throws SQLException   si falla la conexión a la base de datos
     */
    public UserSession login(String username, String password) throws LoginException, SQLException {
        // 1. Validar campos vacíos ANTES de ir a la base de datos
        if (username == null || username.isBlank()) {
            throw new LoginException("El nombre de usuario no puede estar vacío.");
        }
        if (password == null || password.isBlank()) {
            throw new LoginException("La contraseña no puede estar vacía.");
        }

        // 2. Buscar credenciales en MySQL
        Optional<Credentials> found = userRepository.findCredentials(username.strip());
        if (found.isEmpty()) {
            // Mismo mensaje genérico para no revelar si el usuario existe
            throw new LoginException("Usuario o contraseña incorrectos.");
        }

        Credentials credentials = found.get();

        // 3. Verificar BCrypt en Java
        if (!passwordHasher.verify(password, credentials.getPasswordHash())) {
            throw new LoginException("Usuario o contraseña incorrectos.");
        }

        // 4. Construir la sesión
        //    Cuentas que empiezan con el prefijo del rol de prueba (p.ej. "Tester_*")
        //    se marcan como enmascaradas: ven datos de prueba sin revelar valores reales.
        String nombreUsuario = credentials.getUsername();
        boolean enmascarado = esCuentaDePrueba(nombreUsuario);

        return new UserSession(
                credentials.getIdUser(),
                credentials.getUsername(),
                credentials.getRole(),
                credentials.getPersonId(),   // puede ser null
                credentials.getPersonName(),  // puede ser null
                enmascarado
        );
    }

    /**
     * Indica si un nombre de usuario pertenece a una cuenta publica de prueba.
     * El prefijo no distingue mayusculas/minusculas ni espacios externos.
     */
    public static boolean esCuentaDePrueba(String username) {
        return username != null && username.trim().toLowerCase(Locale.ROOT).startsWith("tester");
    }

    // ── Excepción específica de login ───────────────────────────────────
    // Es una clase interna estática: vive dentro de LoginService pero no necesita
    // una instancia de LoginService para existir. Esto mantiene las cosas juntas.
    public static class LoginException extends Exception {
        public LoginException(String message) {
            super(message);
        }
    }
}
