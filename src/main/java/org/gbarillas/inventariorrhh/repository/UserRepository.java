package org.gbarillas.inventariorrhh.repository;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.Credentials;
import org.gbarillas.inventariorrhh.model.PersonalAtencionItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSummary;

/**
 * Repositorio de acceso a datos para usuarios y credenciales.
 *
 * Se comunica exclusivamente mediante procedimientos almacenados
 * (sp_obtener_credenciales, sp_listar_usuarios, sp_crear_usuario,
 *  sp_actualizar_usuario, sp_cambiar_estado_usuario, sp_cambiar_clave).
 */
public class UserRepository {

    private final Db db;

    public UserRepository(Db db) {
        this.db = db;
    }

    /**
     * Obtiene las credenciales para autenticación de un usuario activo.
     */
    public Optional<Credentials> findCredentials(String username) throws SQLException {
        String sql = "{call sp_obtener_credenciales(?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setString(1, username);

            try (ResultSet rs = cs.executeQuery()) {
                if (rs.next()) {
                    int idUser = rs.getInt("id_usuario");
                    String dbUser = rs.getString("usuario");
                    String passwordHash = rs.getString("password_hash");
                    Role role = Role.fromDatabase(rs.getString("rol"));

                    // getObject devuelve null real si MySQL manda NULL
                    Integer personId = rs.getObject("id_persona", Integer.class);
                    String personName = rs.getString("persona_atencion");

                    Credentials credentials = new Credentials(idUser, dbUser, passwordHash, role, personId, personName);
                    return Optional.of(credentials);
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Lista todos los usuarios para la pantalla de administración.
     * Requiere que el usuario que ejecuta sea ENCARGADO o DESARROLLADOR activo.
     */
    public List<UserSummary> listarUsuarios(int idUsuarioAdmin, int idPersonaAdmin) throws SQLException {
        List<UserSummary> list = new ArrayList<>();
        String sql = "{call sp_listar_usuarios(?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuarioAdmin);
            cs.setInt(2, idPersonaAdmin);

            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    int idUser = rs.getInt("id_usuario");
                    String username = rs.getString("usuario");
                    String fullName = rs.getString("nombre_completo");
                    Role role = Role.fromDatabase(rs.getString("rol"));
                    boolean active = rs.getBoolean("activo");
                    int personId = rs.getInt("id_persona");
                    String personName = rs.getString("persona_atencion");

                    list.add(new UserSummary(idUser, username, fullName, role, active, personId, personName));
                }
            }
        }
        return list;
    }

    /**
     * Crea un nuevo usuario y su persona de atención asociada en una sola transacción.
     * Retorna el id_usuario generado por MySQL.
     */
    public int crearUsuario(int idUsuarioAdmin, int idPersonaAdmin,
                            String nombreCompleto, String username,
                            String passwordHash, Role role) throws SQLException {
        String sql = "{call sp_crear_usuario(?, ?, ?, ?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuarioAdmin);
            cs.setInt(2, idPersonaAdmin);
            cs.setString(3, nombreCompleto);
            cs.setString(4, username);
            cs.setString(5, passwordHash);
            cs.setString(6, role.getDatabaseValue());
            cs.registerOutParameter(7, Types.INTEGER);

            cs.executeUpdate();
            return cs.getInt(7);
        }
    }

    /**
     * Actualiza el nombre de usuario y el rol de una cuenta existente.
     */
    public void actualizarUsuario(int idUsuarioAdmin, int idPersonaAdmin,
                                  int idUsuarioDestino, String username,
                                  Role role) throws SQLException {
        String sql = "{call sp_actualizar_usuario(?, ?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuarioAdmin);
            cs.setInt(2, idPersonaAdmin);
            cs.setInt(3, idUsuarioDestino);
            cs.setString(4, username);
            cs.setString(5, role.getDatabaseValue());

            cs.executeUpdate();
        }
    }

    /**
     * Activa o desactiva una cuenta sin borrarla.
     */
    public void cambiarEstadoUsuario(int idUsuarioAdmin, int idPersonaAdmin,
                                     int idUsuarioDestino, boolean activo) throws SQLException {
        String sql = "{call sp_cambiar_estado_usuario(?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuarioAdmin);
            cs.setInt(2, idPersonaAdmin);
            cs.setInt(3, idUsuarioDestino);
            cs.setBoolean(4, activo);

            cs.executeUpdate();
        }
    }

    /**
     * Elimina definitivamente (logica) una cuenta de usuario.
     */
    public void eliminarUsuario(int idUsuarioAdmin, int idPersonaAdmin,
                                 int idUsuarioDestino) throws SQLException {
        String sql = "{call sp_eliminar_usuario(?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuarioAdmin);
            cs.setInt(2, idPersonaAdmin);
            cs.setInt(3, idUsuarioDestino);

            cs.executeUpdate();
        }
    }

    /**
     * Restablece la contraseña de un usuario activo con un nuevo hash BCrypt,
     * validando en MySQL al administrador que autoriza la operación.
     */
    public void cambiarClave(int idUsuarioAdmin, int idPersonaAdmin,
                             int idUsuarioDestino, String passwordHash) throws SQLException {
        String sql = "{call sp_cambiar_clave(?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuarioAdmin);
            cs.setInt(2, idPersonaAdmin);
            cs.setInt(3, idUsuarioDestino);
            cs.setString(4, passwordHash);

            cs.executeUpdate();
        }
    }

    /**
     * Lista todo el personal de atención (activos e inactivos) para la pantalla de administración.
     */
    public List<PersonalAtencionItem> listarTodoPersonalAtencion(int idUsuarioAdmin, int idPersonaAdmin) throws SQLException {
        List<PersonalAtencionItem> list = new ArrayList<>();
        String sql = "{call sp_listar_todo_personal_atencion(?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuarioAdmin);
            cs.setInt(2, idPersonaAdmin);

            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    list.add(new PersonalAtencionItem(
                            rs.getInt("id_persona"),
                            rs.getString("nombre_completo"),
                            rs.getBoolean("activo"),
                            rs.getBoolean("tiene_cuenta_activa")
                    ));
                }
            }
        }
        return list;
    }

    /**
     * Registra una nueva persona en el catálogo de atención en ventanilla.
     */
    public int crearPersonalAtencion(int idUsuarioAdmin, int idPersonaAdmin, String nombreCompleto) throws SQLException {
        String sql = "{call sp_crear_personal_atencion(?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuarioAdmin);
            cs.setInt(2, idPersonaAdmin);
            cs.setString(3, nombreCompleto.strip());
            cs.registerOutParameter(4, Types.INTEGER);

            cs.executeUpdate();
            return cs.getInt(4);
        }
    }

    /**
     * Actualiza el nombre completo de una persona de atención en ventanilla y sus usuarios ligados.
     */
    public void actualizarPersonalAtencion(int idUsuarioAdmin, int idPersonaAdmin,
                                           int idPersonaDestino, String nombreCompleto) throws SQLException {
        String sql = "{call sp_actualizar_personal_atencion(?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuarioAdmin);
            cs.setInt(2, idPersonaAdmin);
            cs.setInt(3, idPersonaDestino);
            cs.setString(4, nombreCompleto.strip());

            cs.executeUpdate();
        }
    }

    /**
     * Activa o desactiva a una persona del catálogo de ventanilla.
     */
    public void cambiarEstadoPersonalAtencion(int idUsuarioAdmin, int idPersonaAdmin,
                                             int idPersonaDestino, boolean activo) throws SQLException {
        String sql = "{call sp_cambiar_estado_personal_atencion(?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuarioAdmin);
            cs.setInt(2, idPersonaAdmin);
            cs.setInt(3, idPersonaDestino);
            cs.setBoolean(4, activo);

            cs.executeUpdate();
        }
    }
}
