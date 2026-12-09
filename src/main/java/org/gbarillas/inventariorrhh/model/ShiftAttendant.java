
package org.gbarillas.inventariorrhh.model;

public class ShiftAttendant {
    
    private final int personId;
    private final String fullName;

    public ShiftAttendant(int personId, String fullName) {
        this.personId = personId;
        this.fullName = fullName;
    }
    
    @Override
    public String toString() {
        return fullName;
}

    public int getPersonId() {
        return personId;
    }

    public String getFullName() {
        return fullName;
    }
    
    
    
}
