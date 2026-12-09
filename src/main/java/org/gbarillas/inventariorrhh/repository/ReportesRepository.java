package org.gbarillas.inventariorrhh.repository;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.HistorialEstadoItem;
import org.gbarillas.inventariorrhh.model.ReporteDetalladoItem;

/**
 * Acceso a datos para la gestión formal de reportes y auditoría de incidencias:
 * - Creación de reportes (sp_crear_reporte)
 * - Aprobación y observaciones (sp_cambiar_estado_reporte)
 * - Corrección y reapertura (sp_reabrir_reporte_observado)
 * - Consulta filtrada de bandeja de reportes (sp_listar_reportes)
 * - Historial de trazabilidad (sp_listar_historial_reporte)
 */
public class ReportesRepository {

    private final Db db;

    public ReportesRepository(Db db) {
        this.db = db;
    }

    /**
     * Registra un nuevo reporte en estado PENDIENTE.
     */
    public int crearReporte(
            int idUsuario,
            String tipoReporte,
            String titulo,
            String descripcion,
            LocalDate periodoInicio,
            LocalDate periodoFin
    ) throws SQLException {
        String sql = "{call sp_crear_reporte(?, ?, ?, ?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuario);
            cs.setString(2, tipoReporte.strip());
            cs.setString(3, titulo.strip());

            if (descripcion != null && !descripcion.isBlank()) {
                cs.setString(4, descripcion.strip());
            } else {
                cs.setNull(4, Types.VARCHAR);
            }

            if (periodoInicio != null) {
                cs.setDate(5, Date.valueOf(periodoInicio));
            } else {
                cs.setNull(5, Types.DATE);
            }

            if (periodoFin != null) {
                cs.setDate(6, Date.valueOf(periodoFin));
            } else {
                cs.setNull(6, Types.DATE);
            }

            cs.registerOutParameter(7, Types.INTEGER);

            cs.executeUpdate();
            return cs.getInt(7);
        }
    }

    /**
     * Cambia el estado de un reporte a OBSERVADO o APROBADO (solo Encargado o Desarrollador).
     */
    public void cambiarEstadoReporte(
            int idUsuarioAdmin,
            int idReporte,
            String nuevoEstado,
            String comentario
    ) throws SQLException {
        String sql = "{call sp_cambiar_estado_reporte(?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuarioAdmin);
            cs.setInt(2, idReporte);
            cs.setString(3, nuevoEstado.strip());

            if (comentario != null && !comentario.isBlank()) {
                cs.setString(4, comentario.strip());
            } else {
                cs.setNull(4, Types.VARCHAR);
            }

            cs.executeUpdate();
        }
    }

    /**
     * Reabre un reporte OBSERVADO corrigiéndolo y devolviéndolo a PENDIENTE.
     */
    public void reabrirReporteObservado(
            int idUsuario,
            int idReporte,
            String comentario
    ) throws SQLException {
        String sql = "{call sp_reabrir_reporte_observado(?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuario);
            cs.setInt(2, idReporte);
            cs.setString(3, comentario.strip());

            cs.executeUpdate();
        }
    }

    /**
     * Lista reportes según filtros de estado, tipo o texto de búsqueda.
     */
    public List<ReporteDetalladoItem> listarReportes(
            String estadoFiltro,
            String tipoFiltro,
            String busqueda
    ) throws SQLException {
        List<ReporteDetalladoItem> lista = new ArrayList<>();
        String sql = "{call sp_listar_reportes(?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setString(1, (estadoFiltro != null && !estadoFiltro.isBlank()) ? estadoFiltro.strip() : "TODOS");
            cs.setString(2, (tipoFiltro != null && !tipoFiltro.isBlank()) ? tipoFiltro.strip() : "TODOS");
            cs.setString(3, (busqueda != null && !busqueda.isBlank()) ? busqueda.strip() : null);

            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    Date dInicio = rs.getDate("periodo_inicio");
                    Date dFin = rs.getDate("periodo_fin");
                    Timestamp tsEnvio = rs.getTimestamp("fecha_envio");

                    LocalDate pInicio = dInicio != null ? dInicio.toLocalDate() : null;
                    LocalDate pFin = dFin != null ? dFin.toLocalDate() : null;
                    LocalDateTime fEnvio = tsEnvio != null ? tsEnvio.toLocalDateTime() : null;

                    lista.add(new ReporteDetalladoItem(
                            rs.getInt("id_reporte"),
                            rs.getString("tipo_reporte"),
                            rs.getString("titulo"),
                            rs.getString("descripcion"),
                            pInicio,
                            pFin,
                            rs.getString("estado"),
                            fEnvio,
                            rs.getString("emisor"),
                            rs.getString("nombre_emisor"),
                            rs.getInt("total_cambios")
                    ));
                }
            }
        }
        return lista;
    }

    /**
     * Consulta el historial completo de cambios de estado para un reporte.
     */
    public List<HistorialEstadoItem> listarHistorialReporte(int idReporte) throws SQLException {
        List<HistorialEstadoItem> lista = new ArrayList<>();
        String sql = "{call sp_listar_historial_reporte(?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idReporte);

            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("fecha_cambio");
                    LocalDateTime fecha = ts != null ? ts.toLocalDateTime() : null;

                    lista.add(new HistorialEstadoItem(
                            rs.getInt("id_historial"),
                            rs.getInt("id_reporte"),
                            rs.getString("estado_anterior"),
                            rs.getString("estado_nuevo"),
                            rs.getString("comentario"),
                            fecha,
                            rs.getString("usuario"),
                            rs.getString("rol_usuario"),
                            rs.getString("nombre_usuario")
                    ));
                }
            }
        }
        return lista;
    }
}
