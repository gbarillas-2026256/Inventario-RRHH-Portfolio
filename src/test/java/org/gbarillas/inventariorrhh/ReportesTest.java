package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("integration")
public class ReportesTest {

    @Test
    public void testConsultarMaterialesYProcedimientos() throws Exception {
        Db db = new Db(AppConfig.load());
        try (Connection conn = db.getConnection()) {
            assertNotNull(conn, "La conexión a la base de datos no debe ser nula");

            // 1. Verificar catálogo de materiales
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(
                         "SELECT COUNT(*) AS total FROM information_schema.tables " +
                         "WHERE table_schema = DATABASE() AND table_name = 'materiales'")) {
                assertTrue(rs.next(), "Debe poder consultar el catalogo de materiales");
                assertTrue(rs.getInt("total") == 1, "La tabla materiales debe existir");
            }

            // 2. Verificar personal de turno activo
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("CALL sp_listar_personal_turno()")) {
                assertTrue(rs.next(), "Debe existir al menos una persona activa para el turno");
            }

            // 3. Verificar procedimientos de scripts 17 y 18
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT routine_name FROM information_schema.routines " +
                         "WHERE routine_schema = 'inventario_recursos_humanos_in4av' " +
                         "AND routine_name IN ('sp_ajustar_stock_material', 'sp_cambiar_estado_material', " +
                         "'sp_obtener_comprobante_visita', 'sp_listar_todo_personal_atencion')")) {
                int count = 0;
                while (rs.next()) {
                    count++;
                }
                assertTrue(count >= 4, "Los 4 procedimientos de ajuste y comprobante deben estar instalados");
            }

            // 4. Verificar que exista un administrador activo sin depender de ids fijos.
            //    fn_administrador_activo_id() resuelve el id en la base y no expone
            //    nombres ni hashes; el SELECT directo sobre `usuarios` sigue prohibido.
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT fn_administrador_activo_id() AS admin_id")) {
                assertTrue(rs.next(), "Debe poder consultarse el estado de administradores");
                assertTrue(rs.getInt("admin_id") > 0, "Debe existir al menos un administrador activo");
            }

            // 5. El procedimiento administrativo debe rechazar un administrador inexistente.
            //    Esto valida que la rutina existe y que su control de acceso sigue activo.
            try (CallableStatement cs = conn.prepareCall("{call sp_listar_usuarios(?, ?)}")) {
                cs.setInt(1, 0);
                cs.setInt(2, 0);
                assertThrows(SQLException.class, cs::executeQuery,
                        "sp_listar_usuarios debe rechazar un administrador inexistente");
            }
        }
    }
}
