package org.gbarillas.inventariorrhh.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.MaterialItem;

/**
 * Acceso a datos para el catálogo de materiales consumibles.
 */
public class MaterialRepository {

    private final Db db;

    public MaterialRepository(Db db) {
        this.db = db;
    }

    /**
     * Lista todos los materiales activos con sus existencias y bandera de carné.
     *
     * R-05 (auditoría): se mantiene SELECT directo. El plan permite SELECT en
     * repositorios, el catálogo no es sensible y rol_inventario_operacion ya tiene
     * SELECT sobre materiales. Migrar a SP queda como mejora futura, no bloqueante.
     */
    public List<MaterialItem> listarMaterialesActivos() throws SQLException {
        List<MaterialItem> list = new ArrayList<>();
        String sql = "SELECT id_material, nombre_material, cantidad_material, es_carnet " +
                     "FROM materiales WHERE activo = true ORDER BY es_carnet DESC, nombre_material ASC";

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                String id = rs.getString("id_material");
                String nombre = rs.getString("nombre_material");
                int stock = rs.getInt("cantidad_material");
                boolean esCarnet = rs.getBoolean("es_carnet");

                list.add(new MaterialItem(id, nombre, stock, esCarnet));
            }
        }
        return list;
    }
}
