package org.gbarillas.inventariorrhh.model;

import java.util.Objects;

/**
 * Representa una fila del listado administrativo de usuarios
 * tal como la devuelve sp_listar_usuarios.
 *
 * Contiene los datos necesarios para mostrar en la TableView de
 * administración y para seleccionar un usuario a editar.
 * NO contiene password_hash (por seguridad, el SP nunca lo expone).
 */
public class UserSummary {

    private final int idUser;
    private final String username;
    private final String fullName;
    private final Role role;
    private final boolean active;
    private final int personId;
    private final String personName;

    public UserSummary(int idUser, String username, String fullName, Role role,
                       boolean active, int personId, String personName) {
        this.idUser = idUser;
        this.username = Objects.requireNonNull(username, "El usuario no puede ser nulo");
        this.fullName = Objects.requireNonNull(fullName, "El nombre completo no puede ser nulo");
        this.role = Objects.requireNonNull(role, "El rol no puede ser nulo");
        this.active = active;
        this.personId = personId;
        this.personName = personName;
    }

    public int getIdUser() {
        return idUser;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    public Role getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public String getStatusDescription() {
        return active ? "Activo" : "Inactivo";
    }

    public int getPersonId() {
        return personId;
    }

    public String getPersonName() {
        return personName;
    }

    @Override
    public String toString() {
        return "%s (%s) - %s".formatted(username, role.getDatabaseValue(), getStatusDescription());
    }
}
