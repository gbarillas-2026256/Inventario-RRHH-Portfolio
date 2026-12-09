package org.gbarillas.inventariorrhh.repository;

import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.BienItem;
import org.gbarillas.inventariorrhh.model.HistorialVerificacionItem;
import org.gbarillas.inventariorrhh.model.ReporteItem;

/**
 * Acceso a datos para el módulo de bienes patrimoniales:
 * - Consulta de estado actual desde la vista v_bienes_estado
 * - Registro de revisiones físicas (sp_verificar_bien)
 * - Consulta de historial de verificaciones por bien (sp_listar_historial_verificaciones_bien)
 * - Consulta de reportes FALTA disponibles (sp_listar_reportes_falta_activos)
 */
public class BienesRepository {

    private final Db db;

    public BienesRepository(Db db) {
        this.db = db;
    }

    /**
     * Lista todos los 60 bienes del resguardo de Recursos Humanos y su último estado de verificación.
     */
    public List<BienItem> listarBienes() throws SQLException {
        List<BienItem> lista = new ArrayList<>();
        String sql = "SELECT no_bien, denominacion, descripcion, no_serie, valor, " +
                     "       verificacion, estado_fisico, fecha_verificacion, observaciones, id_reporte " +
                     "FROM v_bienes_estado " +
                     "ORDER BY (verificacion = 'PENDIENTE') DESC, denominacion ASC, no_bien ASC";

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Timestamp ts = rs.getTimestamp("fecha_verificacion");
                LocalDateTime fecha = ts != null ? ts.toLocalDateTime() : null;

                lista.add(new BienItem(
                        rs.getString("no_bien"),
                        rs.getString("denominacion"),
                        rs.getString("descripcion"),
                        rs.getString("no_serie"),
                        rs.getBigDecimal("valor"),
                        rs.getString("verificacion"),
                        rs.getString("estado_fisico"),
                        fecha,
                        rs.getString("observaciones"),
                        rs.getObject("id_reporte", Integer.class)
                ));
            }
        }
        return lista;
    }

    /**
     * Registra una verificación física (ENCONTRADO o FALTANTE) mediante sp_verificar_bien.
     */
    public int verificarBien(
            int idUsuario,
            int idPersona,
            String noBien,
            String verificacion,
            String estadoFisico,
            String observaciones,
            Integer idReporteExistente
    ) throws SQLException {
        String sql = "{call sp_verificar_bien(?, ?, ?, ?, ?, ?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuario);
            cs.setInt(2, idPersona);
            cs.setString(3, noBien.strip());
            cs.setString(4, verificacion.strip());

            if (estadoFisico != null && !estadoFisico.isBlank()) {
                cs.setString(5, estadoFisico.strip());
            } else {
                cs.setNull(5, Types.VARCHAR);
            }

            if (observaciones != null && !observaciones.isBlank()) {
                cs.setString(6, observaciones.strip());
            } else {
                cs.setNull(6, Types.VARCHAR);
            }

            if (idReporteExistente != null) {
                cs.setInt(7, idReporteExistente);
            } else {
                cs.setNull(7, Types.INTEGER);
            }

            cs.registerOutParameter(8, Types.INTEGER);
            cs.registerOutParameter(9, Types.INTEGER);

            cs.executeUpdate();
            return cs.getInt(8);
        }
    }

    /**
     * Consulta el historial cronológico de revisiones para un bien específico.
     */
    public List<HistorialVerificacionItem> listarHistorialBien(String noBien) throws SQLException {
        List<HistorialVerificacionItem> lista = new ArrayList<>();
        String sql = "{call sp_listar_historial_verificaciones_bien(?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setString(1, noBien.strip());

            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("fecha_verificacion");
                    LocalDateTime fecha = ts != null ? ts.toLocalDateTime() : null;

                    lista.add(new HistorialVerificacionItem(
                            rs.getInt("id_verificacion"),
                            fecha,
                            rs.getString("verificacion"),
                            rs.getString("estado_fisico"),
                            rs.getString("observaciones"),
                            rs.getObject("id_reporte", Integer.class),
                            rs.getString("usuario_registro"),
                            rs.getString("persona_verifico")
                    ));
                }
            }
        }
        return lista;
    }

    /**
     * Consulta los reportes de tipo FALTA activos para enlazar con un bien faltante.
     */
    public List<ReporteItem> listarReportesFaltaActivos() throws SQLException {
        List<ReporteItem> lista = new ArrayList<>();
        String sql = "{call sp_listar_reportes_falta_activos()}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql);
             ResultSet rs = cs.executeQuery()) {

            while (rs.next()) {
                Timestamp ts = rs.getTimestamp("fecha_envio");
                LocalDateTime fecha = ts != null ? ts.toLocalDateTime() : null;

                lista.add(new ReporteItem(
                        rs.getInt("id_reporte"),
                        rs.getString("titulo"),
                        rs.getString("estado"),
                        fecha
                ));
            }
        }
        return lista;
    }
}
