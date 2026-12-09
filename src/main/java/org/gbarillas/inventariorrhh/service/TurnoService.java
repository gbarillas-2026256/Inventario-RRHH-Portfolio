package org.gbarillas.inventariorrhh.service;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.ShiftAttendant;
import org.gbarillas.inventariorrhh.model.UserSession;

/**
 * Servicio para manejar la selección de personal de turno.
 *
 * Después del login, el usuario debe elegir quién está atendiendo
 * físicamente en el turno. Este servicio consulta sp_listar_personal_turno()
 * y devuelve la lista para que el Controller la muestre en un ComboBox.
 */
public class TurnoService {

    private final Db db;

    public TurnoService(Db db) {
        this.db = db;
    }

    /**
     * Obtiene la lista de personal disponible para el turno actual.
     *
     * @return lista de ShiftAttendant (nunca null, puede estar vacía)
     * @throws SQLException si falla la conexión o el procedimiento
     */
    public List<ShiftAttendant> listarPersonalTurno() throws SQLException {
        List<ShiftAttendant> attendants = new ArrayList<>();
        String sql = "{call sp_listar_personal_turno()}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql);
             ResultSet rs = cs.executeQuery()) {

            while (rs.next()) {
                int personId = rs.getInt("id_persona");
                String fullName = rs.getString("nombre_completo");
                attendants.add(new ShiftAttendant(personId, fullName));
            }
        }

        return attendants;
    }

    /**
     * Variante para la sesion activa: en modo de prueba no se muestra el
     * personal real que atiende el turno.
     */
    public List<ShiftAttendant> listarPersonalTurno(UserSession session) throws SQLException {
        if (session != null && session.isMasked()) {
            return List.of();
        }
        return listarPersonalTurno();
    }
}
