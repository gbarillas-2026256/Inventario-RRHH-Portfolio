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
import org.gbarillas.inventariorrhh.model.EventoCalendarioItem;
import org.gbarillas.inventariorrhh.model.SolicitudAusenciaItem;

/**
 * Acceso a datos para el módulo de Calendario Institucional,
 * Control de Ausencias y Programación de Vacaciones.
 *
 * Todos los accesos se realizan mediante procedimientos almacenados.
 * Nunca se ejecuta INSERT/UPDATE/DELETE directo.
 */
public class CalendarioRepository {

    private final Db db;

    public CalendarioRepository(Db db) {
        this.db = db;
    }

    // ══════════════════ EVENTOS DEL CALENDARIO ══════════════════

    public int crearEvento(String titulo, String descripcion,
                           LocalDate fechaInicio, LocalDate fechaFin,
                           String tipoEvento, String aplicaA,
                           int idUsuario) throws SQLException {
        String sql = "{call sp_crear_evento_calendario(?, ?, ?, ?, ?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setString(1, titulo);
            if (descripcion != null && !descripcion.isBlank()) {
                cs.setString(2, descripcion);
            } else {
                cs.setNull(2, Types.VARCHAR);
            }
            cs.setDate(3, Date.valueOf(fechaInicio));
            cs.setDate(4, Date.valueOf(fechaFin));
            cs.setString(5, tipoEvento);
            cs.setString(6, aplicaA);
            cs.setInt(7, idUsuario);
            cs.registerOutParameter(8, Types.INTEGER);

            cs.executeUpdate();
            return cs.getInt(8);
        }
    }

    public void actualizarEvento(int idEvento, String titulo, String descripcion,
                                  LocalDate fechaInicio, LocalDate fechaFin,
                                  String tipoEvento, String aplicaA,
                                  boolean activo, int idUsuario) throws SQLException {
        String sql = "{call sp_actualizar_evento_calendario(?, ?, ?, ?, ?, ?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idEvento);
            cs.setString(2, titulo);
            if (descripcion != null && !descripcion.isBlank()) {
                cs.setString(3, descripcion);
            } else {
                cs.setNull(3, Types.VARCHAR);
            }
            cs.setDate(4, Date.valueOf(fechaInicio));
            cs.setDate(5, Date.valueOf(fechaFin));
            cs.setString(6, tipoEvento);
            cs.setString(7, aplicaA);
            cs.setBoolean(8, activo);
            cs.setInt(9, idUsuario);

            cs.executeUpdate();
        }
    }

    public void eliminarEvento(int idEvento, int idUsuario) throws SQLException {
        String sql = "{call sp_eliminar_evento_calendario(?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {
            cs.setInt(1, idEvento);
            cs.setInt(2, idUsuario);
            cs.executeUpdate();
        }
    }

    public List<EventoCalendarioItem> listarEventos(int mes, int anio) throws SQLException {
        List<EventoCalendarioItem> lista = new ArrayList<>();
        String sql = "{call sp_listar_eventos_calendario(?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, mes);
            cs.setInt(2, anio);

            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    Date dInicio = rs.getDate("fecha_inicio");
                    Date dFin = rs.getDate("fecha_fin");
                    Timestamp tsCreacion = rs.getTimestamp("fecha_creacion");

                    lista.add(new EventoCalendarioItem(
                            rs.getInt("id_evento"),
                            rs.getString("titulo"),
                            rs.getString("descripcion"),
                            dInicio != null ? dInicio.toLocalDate() : null,
                            dFin != null ? dFin.toLocalDate() : null,
                            rs.getString("tipo_evento"),
                            rs.getString("aplica_a"),
                            rs.getBoolean("activo"),
                            rs.getString("creado_por"),
                            rs.getString("nombre_creador"),
                            tsCreacion != null ? tsCreacion.toLocalDateTime() : null
                    ));
                }
            }
        }
        return lista;
    }

    // ══════════════════ SOLICITUDES DE AUSENCIA ══════════════════

    public int solicitarAusencia(int idPersona, String tipoSolicitud,
                                  LocalDate fechaInicio, LocalDate fechaFin,
                                  String motivo, String documentoRef,
                                  int idUsuario) throws SQLException {
        String sql = "{call sp_solicitar_ausencia(?, ?, ?, ?, ?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idPersona);
            cs.setString(2, tipoSolicitud);
            cs.setDate(3, Date.valueOf(fechaInicio));
            cs.setDate(4, Date.valueOf(fechaFin));
            if (motivo != null && !motivo.isBlank()) {
                cs.setString(5, motivo);
            } else {
                cs.setNull(5, Types.VARCHAR);
            }
            if (documentoRef != null && !documentoRef.isBlank()) {
                cs.setString(6, documentoRef);
            } else {
                cs.setNull(6, Types.VARCHAR);
            }
            cs.setInt(7, idUsuario);
            cs.registerOutParameter(8, Types.INTEGER);

            cs.executeUpdate();
            return cs.getInt(8);
        }
    }

    public void resolverSolicitud(int idSolicitud, String estadoNuevo,
                                   int idUsuario, String observaciones) throws SQLException {
        String sql = "{call sp_resolver_solicitud_ausencia(?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idSolicitud);
            cs.setString(2, estadoNuevo);
            cs.setInt(3, idUsuario);
            if (observaciones != null && !observaciones.isBlank()) {
                cs.setString(4, observaciones);
            } else {
                cs.setNull(4, Types.VARCHAR);
            }

            cs.executeUpdate();
        }
    }

    public void cancelarSolicitud(int idSolicitud, int idUsuario,
                                   String observaciones) throws SQLException {
        String sql = "{call sp_cancelar_solicitud_ausencia(?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idSolicitud);
            cs.setInt(2, idUsuario);
            if (observaciones != null && !observaciones.isBlank()) {
                cs.setString(3, observaciones);
            } else {
                cs.setNull(3, Types.VARCHAR);
            }

            cs.executeUpdate();
        }
    }

    public List<SolicitudAusenciaItem> listarSolicitudes(int idUsuario, Integer idPersona,
                                                          String estado, Integer mes,
                                                          Integer anio) throws SQLException {
        List<SolicitudAusenciaItem> lista = new ArrayList<>();
        String sql = "{call sp_listar_solicitudes_ausencia(?, ?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuario);
            if (idPersona != null) {
                cs.setInt(2, idPersona);
            } else {
                cs.setNull(2, Types.INTEGER);
            }
            cs.setString(3, estado);
            if (mes != null) {
                cs.setInt(4, mes);
            } else {
                cs.setNull(4, Types.INTEGER);
            }
            if (anio != null) {
                cs.setInt(5, anio);
            } else {
                cs.setNull(5, Types.INTEGER);
            }

            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapSolicitud(rs));
                }
            }
        }
        return lista;
    }

    public List<SolicitudAusenciaItem> listarAusenciasMes(int mes, int anio) throws SQLException {
        List<SolicitudAusenciaItem> lista = new ArrayList<>();
        String sql = "{call sp_listar_ausencias_mes(?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, mes);
            cs.setInt(2, anio);

            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    Date dInicio = rs.getDate("fecha_inicio");
                    Date dFin = rs.getDate("fecha_fin");

                    lista.add(new SolicitudAusenciaItem(
                            rs.getInt("id_solicitud"),
                            rs.getInt("id_persona"),
                            rs.getString("nombre_persona"),
                            rs.getString("tipo_solicitud"),
                            dInicio != null ? dInicio.toLocalDate() : null,
                            dFin != null ? dFin.toLocalDate() : null,
                            rs.getInt("dias_habiles"),
                            null, null,
                            rs.getString("estado"),
                            null, null, null, null, null, null, null
                    ));
                }
            }
        }
        return lista;
    }

    public int contarDiasHabiles(LocalDate fechaInicio, LocalDate fechaFin) throws SQLException {
        String sql = "{call sp_contar_dias_habiles(?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setDate(1, Date.valueOf(fechaInicio));
            cs.setDate(2, Date.valueOf(fechaFin));
            cs.registerOutParameter(3, Types.INTEGER);

            cs.executeUpdate();
            return cs.getInt(3);
        }
    }

    // ── Mapeo de ResultSet completo de solicitud ──
    private SolicitudAusenciaItem mapSolicitud(ResultSet rs) throws SQLException {
        Date dInicio = rs.getDate("fecha_inicio");
        Date dFin = rs.getDate("fecha_fin");
        Timestamp tsRegistro = rs.getTimestamp("fecha_registro");
        Timestamp tsResolucion = rs.getTimestamp("fecha_resolucion");

        return new SolicitudAusenciaItem(
                rs.getInt("id_solicitud"),
                rs.getInt("id_persona"),
                rs.getString("nombre_persona"),
                rs.getString("tipo_solicitud"),
                dInicio != null ? dInicio.toLocalDate() : null,
                dFin != null ? dFin.toLocalDate() : null,
                rs.getInt("dias_habiles"),
                rs.getString("motivo"),
                rs.getString("documento_referencia"),
                rs.getString("estado"),
                tsRegistro != null ? tsRegistro.toLocalDateTime() : null,
                rs.getString("registrado_por"),
                rs.getString("nombre_registro"),
                tsResolucion != null ? tsResolucion.toLocalDateTime() : null,
                rs.getString("resuelto_por"),
                rs.getString("nombre_resolucion"),
                rs.getString("observaciones_resolucion")
        );
    }
}
