package org.gbarillas.inventariorrhh.service;

import java.sql.SQLException;
import java.util.List;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.MaterialItem;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.repository.MaterialRepository;

/**
 * Servicio para consultar el catálogo de materiales consumibles.
 */
public class MaterialService {

    private final MaterialRepository materialRepository;

    public MaterialService(Db db) {
        this.materialRepository = new MaterialRepository(db);
    }

    public List<MaterialItem> listarMaterialesActivos() throws SQLException {
        return materialRepository.listarMaterialesActivos();
    }

    /**
     * Variante para la sesion activa: en modo de prueba no se expone el
     * catalogo real de materiales.
     */
    public List<MaterialItem> listarMaterialesActivos(UserSession session) throws SQLException {
        if (session != null && session.isMasked()) {
            return List.of();
        }
        return listarMaterialesActivos();
    }
}
