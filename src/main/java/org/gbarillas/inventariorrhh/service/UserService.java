package org.gbarillas.inventariorrhh.service;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.PersonalAtencionItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.model.UserSummary;
import org.gbarillas.inventariorrhh.repository.UserRepository;
import org.gbarillas.inventariorrhh.security.PasswordHasher;

/**
 * Servicio de lógica de negocio para la gestión administrativa de usuarios.
 *
 * Aplica validaciones de reglas de negocio antes de consultar a MySQL,
 * verifica que solo administradores (ENCARGADO o DESARROLLADOR) ejecuten
 * estas acciones y hashea las contraseñas con BCrypt.
 */
public class UserService {

    public static final int MIN_PASSWORD_LENGTH = 12;
    public static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;

    public UserService(Db db, PasswordHasher passwordHasher) {
        this(new UserRepository(db), passwordHasher);
    }

    /**
     * Constructor para pruebas: permite inyectar un repositorio controlado
     * sin abrir una conexión real a MySQL.
     */
    UserService(UserRepository userRepository, PasswordHasher passwordHasher) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
    }

    /**
     * Lista todos los usuarios registrados.
     */
    public List<UserSummary> listarUsuarios(UserSession admin) throws ValidationException, SQLException {
        validarPermisosAdministrador(admin);
        if (admin.isMasked()) {
            return List.of();
        }
        return userRepository.listarUsuarios(admin.getIdUser(), admin.getPersonId());
    }

    /**
     * Registra un nuevo usuario con su persona de atención y contraseña hasheada.
     */
    public int crearUsuario(UserSession admin, String fullName, String username,
                            String plainPassword, Role role) throws ValidationException, SQLException {
        validarPermisosAdministrador(admin);

        if (fullName == null || fullName.isBlank()) {
            throw new ValidationException("El nombre completo es obligatorio.");
        }
        if (fullName.strip().length() > 100) {
            throw new ValidationException("El nombre no puede tener más de 100 caracteres.");
        }

        String sanitizedUser = validarYLimpiarUsername(username);
        if (admin.isMasked() && !sanitizedUser.toLowerCase(Locale.ROOT).startsWith("tester")) {
            throw new ValidationException(
                    "En el modo de prueba, el nombre de usuario debe empezar con 'Tester' "
                    + "para que la cuenta creada también mantenga los datos ocultos.");
        }
        if (admin.isMasked() && !fullName.strip().toLowerCase(Locale.ROOT).startsWith("tester")) {
            throw new ValidationException(
                    "En el modo de prueba, el nombre completo debe empezar con 'Tester'.");
        }
        validarPoliticaContrasena(plainPassword);

        if (role == null) {
            throw new ValidationException("Debe seleccionar un rol para el usuario.");
        }

        // Generar hash BCrypt (costo 12)
        String passwordHash = passwordHasher.hash(plainPassword);

        return userRepository.crearUsuario(
                admin.getIdUser(),
                admin.getPersonId(),
                fullName.strip(),
                sanitizedUser,
                passwordHash,
                role
        );
    }

    /**
     * Actualiza el nombre de usuario y rol. Opcionalmente actualiza la contraseña si no está vacía.
     * Valida la política de contraseña ANTES de modificar usuario/rol para evitar actualizaciones parciales.
     */
    public void actualizarUsuario(UserSession admin, int targetUserId, String username,
                                  Role role, String newPlainPasswordOrNull) throws ValidationException, SQLException {
        validarPermisosAdministrador(admin);

        String sanitizedUser = validarYLimpiarUsername(username);
        if (admin.isMasked() && !sanitizedUser.toLowerCase(Locale.ROOT).startsWith("tester")) {
            throw new ValidationException(
                    "En el modo de prueba, el nombre de usuario debe empezar con 'Tester'.");
        }
        if (role == null) {
            throw new ValidationException("Debe seleccionar un rol válido.");
        }

        validarDestinoTester(admin, targetUserId);

        String newHash = null;
        if (newPlainPasswordOrNull != null && !newPlainPasswordOrNull.isEmpty()) {
            validarPoliticaContrasena(newPlainPasswordOrNull);
            newHash = passwordHasher.hash(newPlainPasswordOrNull);
        }

        // 1. Actualizar datos en MySQL
        userRepository.actualizarUsuario(
                admin.getIdUser(),
                admin.getPersonId(),
                targetUserId,
                sanitizedUser,
                role
        );

        // 2. Si se ingresó una nueva contraseña válida, actualizarla con trazabilidad de administrador
        if (newHash != null) {
            userRepository.cambiarClave(admin.getIdUser(), admin.getPersonId(), targetUserId, newHash);
        }
    }

    /**
     * Activa o desactiva una cuenta de usuario.
     */
    public void cambiarEstadoUsuario(UserSession admin, int targetUserId, boolean active)
            throws ValidationException, SQLException {
        validarPermisosAdministrador(admin);
        validarDestinoTester(admin, targetUserId);

        if (admin.getIdUser() == targetUserId && !active) {
            throw new ValidationException("No puede desactivar su propia cuenta de administrador.");
        }

        userRepository.cambiarEstadoUsuario(admin.getIdUser(), admin.getPersonId(), targetUserId, active);
    }

    /**
     * Elimina definitivamente (logica) una cuenta de usuario.
     */
    public void eliminarUsuario(UserSession admin, int targetUserId)
            throws ValidationException, SQLException {
        validarPermisosAdministrador(admin);
        validarDestinoTester(admin, targetUserId);

        if (admin.getIdUser() == targetUserId) {
            throw new ValidationException("No puede eliminar su propia cuenta de administrador.");
        }

        userRepository.eliminarUsuario(admin.getIdUser(), admin.getPersonId(), targetUserId);
    }

    // ── Catálogo de Personal de Atención en Ventanilla ──────────────────

    /**
     * Lista todo el personal de ventanilla (activos e inactivos).
     */
    public List<PersonalAtencionItem> listarTodoPersonalAtencion(UserSession admin) throws ValidationException, SQLException {
        validarPermisosAdministrador(admin);
        if (admin.isMasked()) {
            return List.of();
        }
        return userRepository.listarTodoPersonalAtencion(admin.getIdUser(), admin.getPersonId());
    }

    /**
     * Registra una nueva persona en el catálogo de ventanilla.
     */
    public int crearPersonalAtencion(UserSession admin, String nombreCompleto) throws ValidationException, SQLException {
        validarPermisosAdministrador(admin);

        if (nombreCompleto == null || nombreCompleto.isBlank()) {
            throw new ValidationException("El nombre completo de la persona es obligatorio.");
        }
        if (nombreCompleto.strip().length() > 100) {
            throw new ValidationException("El nombre no puede exceder 100 caracteres.");
        }
        if (admin.isMasked() && !nombreCompleto.strip().toLowerCase(Locale.ROOT).startsWith("tester")) {
            throw new ValidationException(
                    "En el modo de prueba, el nombre del personal debe empezar con 'Tester'.");
        }

        return userRepository.crearPersonalAtencion(admin.getIdUser(), admin.getPersonId(), nombreCompleto.strip());
    }

    /**
     * Actualiza el nombre de una persona de atención y sincroniza sus usuarios vinculados.
     */
    public void actualizarPersonalAtencion(UserSession admin, int idPersonaDestino, String nombreCompleto) throws ValidationException, SQLException {
        validarPermisosAdministrador(admin);

        if (idPersonaDestino <= 0) {
            throw new ValidationException("Debe seleccionar una persona válida.");
        }
        if (nombreCompleto == null || nombreCompleto.isBlank()) {
            throw new ValidationException("El nombre completo no puede quedar vacío.");
        }
        if (nombreCompleto.strip().length() > 100) {
            throw new ValidationException("El nombre no puede exceder 100 caracteres.");
        }
        validarPersonaTester(admin, idPersonaDestino);
        if (admin.isMasked() && !nombreCompleto.strip().toLowerCase(Locale.ROOT).startsWith("tester")) {
            throw new ValidationException(
                    "En el modo de prueba, el nombre del personal debe empezar con 'Tester'.");
        }

        userRepository.actualizarPersonalAtencion(admin.getIdUser(), admin.getPersonId(), idPersonaDestino, nombreCompleto.strip());
    }

    /**
     * Activa o desactiva una persona del catálogo de ventanilla.
     */
    public void cambiarEstadoPersonalAtencion(UserSession admin, int idPersonaDestino, boolean activo) throws ValidationException, SQLException {
        validarPermisosAdministrador(admin);

        if (idPersonaDestino <= 0) {
            throw new ValidationException("Debe seleccionar una persona válida.");
        }
        validarPersonaTester(admin, idPersonaDestino);

        if (admin.getPersonId() == idPersonaDestino && !activo) {
            throw new ValidationException("No puede desactivar a la persona ligada a su propia sesión activa.");
        }

        userRepository.cambiarEstadoPersonalAtencion(admin.getIdUser(), admin.getPersonId(), idPersonaDestino, activo);
    }

    // ── Validaciones internas ───────────────────────────────────────────

    /**
     * En una sesión enmascarada solo se pueden administrar cuentas Tester.
     * Sin esta barrera, un ID conocido permitiría modificar una cuenta real
     * aunque la interfaz muestre la lista vacía.
     */
    private void validarDestinoTester(UserSession admin, int targetUserId)
            throws ValidationException, SQLException {
        if (!admin.isMasked()) {
            return;
        }
        UserSummary target = buscarUsuario(admin, targetUserId);
        if (target == null) {
            throw new ValidationException("El usuario destino no existe o fue eliminado.");
        }
        if (!LoginService.esCuentaDePrueba(target.getUsername())) {
            throw new ValidationException(
                    "En el modo de prueba solo puede administrar cuentas cuyo usuario empiece con 'Tester'.");
        }
    }

    private UserSummary buscarUsuario(UserSession admin, int targetUserId) throws SQLException {
        for (UserSummary usuario : userRepository.listarUsuarios(admin.getIdUser(), admin.getPersonId())) {
            if (usuario.getIdUser() == targetUserId) {
                return usuario;
            }
        }
        return null;
    }

    /**
     * En una sesión enmascarada solo se puede administrar personal vinculado
     * a una cuenta Tester.
     */
    private void validarPersonaTester(UserSession admin, int idPersonaDestino)
            throws ValidationException, SQLException {
        if (!admin.isMasked()) {
            return;
        }
        for (UserSummary usuario : userRepository.listarUsuarios(admin.getIdUser(), admin.getPersonId())) {
            if (usuario.getPersonId() == idPersonaDestino
                    && LoginService.esCuentaDePrueba(usuario.getUsername())) {
                return;
            }
        }
        throw new ValidationException(
                "En el modo de prueba solo puede administrar personal vinculado a cuentas Tester.");
    }

    private void validarPermisosAdministrador(UserSession admin) throws ValidationException {
        if (admin == null) {
            throw new ValidationException("No hay una sesión activa.");
        }
        if (admin.getRole() != Role.MANAGER && admin.getRole() != Role.DEVELOPER) {
            throw new ValidationException("Acceso denegado: solo un Encargado o Desarrollador puede gestionar usuarios.");
        }
        if (admin.getPersonId() == null) {
            throw new ValidationException("La sesión de administrador no tiene una persona asociada válida.");
        }
    }

    public static void validarPoliticaContrasena(String plainPassword) throws ValidationException {
        if (plainPassword == null || plainPassword.isBlank()) {
            throw new ValidationException("La contraseña es obligatoria.");
        }
        if (plainPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new ValidationException(
                    "La contraseña debe tener al menos " + MIN_PASSWORD_LENGTH + " caracteres (política NIST/OWASP).");
        }
        if (plainPassword.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new ValidationException(
                    "La contraseña no puede superar los " + MAX_PASSWORD_BYTES + " bytes.");
        }
    }

    private String validarYLimpiarUsername(String username) throws ValidationException {
        if (username == null || username.isBlank()) {
            throw new ValidationException("El nombre de usuario es obligatorio.");
        }
        String clean = username.strip();
        if (!clean.matches("^[A-Za-z0-9._-]{3,25}$")) {
            throw new ValidationException("El usuario debe tener entre 3 y 25 caracteres (letras, números, puntos, guiones).");
        }
        return clean;
    }

    public static class ValidationException extends Exception {
        public ValidationException(String message) {
            super(message);
        }
    }
}
