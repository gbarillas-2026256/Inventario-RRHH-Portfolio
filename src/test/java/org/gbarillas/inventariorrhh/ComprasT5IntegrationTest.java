package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.repository.ComprasRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Prueba de integracion del modulo T5 contra la base configurada.
 *
 * Es de solo lectura: recorre los listados reales y comprueba que la
 * devolucion a proveedor rechaza una sesion invalida antes de escribir.
 * El camino feliz de devolucion (kardex y stock) se cubre en la
 * regresion SQL T5-08 sobre la base desechable.
 */
@Tag("integration")
public class ComprasT5IntegrationTest {

    @Test
    public void testListadosT5YControlDeAcceso() throws Exception {
        Db db = new Db(AppConfig.load());
        int adminId;
        try (Connection conn = db.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT fn_administrador_activo_id() AS admin_id")) {
            assertTrue(rs.next(), "Debe poder resolverse un administrador activo");
            adminId = rs.getInt("admin_id");
            assertTrue(adminId > 0, "Debe existir al menos un administrador activo");
        }

        ComprasRepository repo = new ComprasRepository(db);
        assertNotNull(repo.listarProveedores(adminId), "Proveedores T5 debe responder");
        assertNotNull(repo.listarSolicitudes(adminId), "Solicitudes T5 debe responder");
        assertNotNull(repo.listarIngresos(adminId), "Ingresos T5 debe responder");
        assertNotNull(repo.listarDevoluciones(adminId), "Devoluciones T5 debe responder");
        assertNotNull(repo.listarBitacora(adminId, "COMPRAS", null, null), "Bitacora T5 debe responder");
        assertNotNull(repo.listarExtravios(adminId, null, null), "Extravios T5 debe responder");

        // Persona 0 no corresponde al administrador: la rutina debe rechazar
        // la llamada antes de insertar la devolucion o mover stock.
        assertThrows(SQLException.class,
                () -> repo.registrarDevolucion(adminId, 0, Integer.MAX_VALUE, 1, "prueba T5"),
                "registrarDevolucion debe rechazar una persona de sesion invalida");
    }
}
