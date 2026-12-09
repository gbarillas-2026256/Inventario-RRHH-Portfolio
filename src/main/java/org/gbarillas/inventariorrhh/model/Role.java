
package org.gbarillas.inventariorrhh.model;

public enum Role {
    
    //Parte	Qué hace
    //OPERATOR("OPERADOR")	Crea el valor OPERATOR y le asigna el texto "OPERADOR", que es el que guarda MySQL.
    //private final String databaseValue;	Es el campo donde cada rol guarda su texto. Es uno solo, no uno por rol. Eso era lo que intentabas con tus tres líneas.
    //Role(String databaseValue)	El constructor. Recibe el texto entre paréntesis de cada valor y lo guarda. Un constructor de enum es siempre privado, aunque no lo escribas.
    //getDatabaseValue()	Devuelve ese texto, por si necesitas enviar el rol a MySQL.
    //fromDatabase(String value)	Recibe lo que llega de MySQL y devuelve el rol correspondiente.
    //values()	Lista todos los valores del enum. El for los recorre hasta encontrar el que coincide.
    //throw new IllegalArgumentException	Si llega un texto desconocido, el programa falla en vez de dejar pasar a alguien sin rol. En seguridad, esto es lo correcto.
    
    OPERATOR("OPERADOR"),
    MANAGER("ENCARGADO"),
    DEVELOPER("DESARROLLADOR");

    private final String databaseValue;

    Role(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String getDatabaseValue() {
        return databaseValue;
    }

    public static Role fromDatabase(String value) {
        for (Role role : values()) {
            if (role.databaseValue.equals(value)) {
                return role;
            }
        }
        throw new IllegalArgumentException("Unknown role: " + value);
    }
    
}
