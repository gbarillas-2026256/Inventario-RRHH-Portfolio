
package org.gbarillas.inventariorrhh.model;

import java.util.Objects;

public class Credentials {
    
    private final int idUser;
    private final String username;
    private final String passwordHash;
    private final Role role;
    private final Integer personId;   // Integer porque id_persona puede ser NULL en MySQL
    private final String personName;  // puede ser null (cuenta técnica sin persona)

    public Credentials(int idUser, String username, String passwordHash, Role role, Integer personId, String personName) {
        this.idUser = idUser;
        this.username = Objects.requireNonNull(username);
        this.passwordHash = Objects.requireNonNull(passwordHash);
        this.role = Objects.requireNonNull(role);
        this.personId = personId;       // acepta null
        this.personName = personName;   // acepta null
    }

    public int getIdUser() {
        return idUser;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public Integer getPersonId() {
        return personId;
    }

    public String getPersonName() {
        return personName;
    }
    
    
    
}
