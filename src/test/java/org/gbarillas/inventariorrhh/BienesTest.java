package org.gbarillas.inventariorrhh;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
public class BienesTest {

    @Test
    public void testConsultarBienesVista() throws Exception {
        Db db = new Db(AppConfig.load());
        try (Connection conn = db.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT count(*) as total FROM v_bienes_estado")) {

            assertTrue(rs.next());
            int total = rs.getInt("total");
            assertEquals(60, total, "La vista v_bienes_estado debe contener los 60 bienes del resguardo");
        }
    }
}
