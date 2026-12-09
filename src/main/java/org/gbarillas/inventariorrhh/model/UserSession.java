
package org.gbarillas.inventariorrhh.model;

import java.util.Objects;


public class UserSession {
    
    private final int idUser;
    private final String username;
    private final Role role;
    private final Integer personId;   // Integer porque puede ser NULL (cuenta técnica)
    private final String personName;  // puede ser null
    private final boolean masked;     // true para cuentas de prueba: enmascara valores monetarios

    public UserSession(int idUser, String username, Role role, Integer personId, String personName) {
        this(idUser, username, role, personId, personName, false);
    }
    
    public UserSession(int idUser, String username, Role role, Integer personId, String personName, boolean masked) {
        this.idUser = idUser;
        this.username = Objects.requireNonNull(username);
        this.role = Objects.requireNonNull(role);
        this.personId = personId;       // acepta null
        this.personName = personName;   // acepta null
        this.masked = masked;
    }

    public int getIdUser() {
        return idUser;
    }

    public String getUsername() {
        return username;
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

    public boolean isMasked() {
        return masked;
    }

    
}
