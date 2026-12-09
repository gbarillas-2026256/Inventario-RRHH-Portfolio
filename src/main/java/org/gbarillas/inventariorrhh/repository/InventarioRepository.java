package org.gbarillas.inventariorrhh.repository;

import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.ConstanciaCarnetItem;
import org.gbarillas.inventariorrhh.model.InventarioMensualItem;
import org.gbarillas.inventariorrhh.model.MaterialItem;
import org.gbarillas.inventariorrhh.model.NotificacionItem;

/**
 * Acceso a datos para el módulo de inventario:
 * - Balance mensual de kardex (sp_listar_inventario_mensual)
 * - Alta de nuevos materiales y saldo inicial (sp_crear_material_inicial)
 * - Registro de mermas y tarjetas dañadas (sp_registrar_merma)
 * - Constancia mensual de carnets por renglón (sp_listar_constancia_carnets)
 * - Catálogo completo de materiales
 */
public class InventarioRepository {

    private final Db db;

    public InventarioRepository(Db db) {
        this.db = db;
    }

    /**
     * Consulta el balance mensual del kardex para todos los materiales activos.
     */
    public List<InventarioMensualItem> listarInventarioMensual(LocalDate mes) throws SQLException {
        List<InventarioMensualItem> lista = new ArrayList<>();
        String sql = "{call sp_listar_inventario_mensual(?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setDate(1, Date.valueOf(mes));

            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    lista.add(new InventarioMensualItem(
                            rs.getInt("numero"),
                            rs.getString("codigo"),
                            rs.getString("material"),
                            rs.getInt("saldo_inicial"),
                            rs.getInt("entradas"),
                            rs.getInt("salidas"),
                            rs.getInt("saldo_final")
                    ));
                }
            }
        }
        return lista;
    }

    /**
     * Registra un nuevo material en el catálogo y su saldo inicial en kardex como AJUSTE.
     */
    public void crearMaterialInicial(
            int idUsuario,
            int idPersona,
            String idMaterial,
            String nombreMaterial,
            int cantidadInicial,
            boolean esCarnet,
            BigDecimal precioMaterial,
            String motivo
    ) throws SQLException {
        String sql = "{call sp_crear_material_inicial(?, ?, ?, ?, ?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuario);
            cs.setInt(2, idPersona);
            cs.setString(3, idMaterial.strip());
            cs.setString(4, nombreMaterial.strip());
            cs.setInt(5, cantidadInicial);
            cs.setBoolean(6, esCarnet);
            if (precioMaterial != null) {
                cs.setBigDecimal(7, precioMaterial);
            } else {
                cs.setNull(7, Types.DECIMAL);
            }
            cs.setString(8, motivo.strip());

            cs.executeUpdate();
        }
    }

    /**
     * Registra una merma de material o carnet arruinado, descontando stock e insertando en kardex.
     */
    public int registrarMerma(
            int idUsuario,
            int idPersona,
            String idMaterial,
            int cantidad,
            String codigoCarnet,
            String motivo
    ) throws SQLException {
        String sql = "{call sp_registrar_merma(?, ?, ?, ?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuario);
            cs.setInt(2, idPersona);
            cs.setString(3, idMaterial.strip());
            cs.setInt(4, cantidad);
            if (codigoCarnet != null && !codigoCarnet.isBlank()) {
                cs.setString(5, codigoCarnet.strip());
            } else {
                cs.setNull(5, Types.VARCHAR);
            }
            cs.setString(6, motivo.strip());
            cs.registerOutParameter(7, Types.INTEGER);

            cs.executeUpdate();
            return cs.getInt(7);
        }
    }

    /**
     * Genera la constancia mensual de carnets emitidos para un renglón presupuestario.
     */
    public List<ConstanciaCarnetItem> listarConstanciaCarnets(LocalDate mes, String renglon) throws SQLException {
        List<ConstanciaCarnetItem> lista = new ArrayList<>();
        String sql = "{call sp_listar_constancia_carnets(?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setDate(1, Date.valueOf(mes));
            cs.setString(2, renglon.strip());

            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    lista.add(new ConstanciaCarnetItem(
                            rs.getInt("numero"),
                            rs.getString("id"),
                            rs.getString("apellido_1"),
                            rs.getString("apellido_2"),
                            rs.getString("nombres"),
                            rs.getString("tarjeta")
                    ));
                }
            }
        }
        return lista;
    }

    /**
     * Lista todos los materiales (activos o inactivos) con su detalle y precio.
     *
     * R-05 (auditoría): se mantiene SELECT directo por la misma razón que
     * MaterialRepository.listarMaterialesActivos(): lectura no sensible y permiso
     * SELECT ya concedido. Evaluado y diferido.
     */
    public List<MaterialItem> listarCatalogoCompleto() throws SQLException {
        List<MaterialItem> lista = new ArrayList<>();
        String sql = "SELECT id_material, nombre_material, cantidad_material, precio_material, es_carnet, activo " +
                     "FROM materiales ORDER BY es_carnet DESC, activo DESC, nombre_material ASC";

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                lista.add(new MaterialItem(
                        rs.getString("id_material"),
                        rs.getString("nombre_material"),
                        rs.getInt("cantidad_material"),
                        rs.getBoolean("es_carnet"),
                        rs.getBigDecimal("precio_material"),
                        rs.getBoolean("activo")
                ));
            }
        }
        return lista;
    }

    /**
     * Reabastece o ajusta el stock de un material o carnet existente en inventario y kardex.
     */
    public void ajustarStockMaterial(
            int idUsuario,
            int idPersona,
            String idMaterial,
            int cantidadAjuste,
            String motivo
    ) throws SQLException {
        String sql = "{call sp_ajustar_stock_material(?, ?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuario);
            cs.setInt(2, idPersona);
            cs.setString(3, idMaterial.strip());
            cs.setInt(4, cantidadAjuste);
            cs.setString(5, motivo.strip());

            cs.executeUpdate();
        }
    }

    /**
     * Cambia el estado activo/inactivo (baja lógica o reactivación) de un material en el catálogo.
     */
    public void cambiarEstadoMaterial(
            int idUsuario,
            String idMaterial,
            boolean nuevoEstado
    ) throws SQLException {
        String sql = "{call sp_cambiar_estado_material(?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuario);
            cs.setString(2, idMaterial.strip());
            cs.setBoolean(3, nuevoEstado);

            cs.executeUpdate();
        }
    }

    /**
     * Solicita la eliminación de un material: crea las notificaciones auditadas
     * para ENCARGADO y DESARROLLADOR con el desglose de movimientos, sin borrar
     * todavía el material ni su historial.
     */
    public void eliminarMaterial(
            int idUsuario,
            int idPersona,
            String idMaterial
    ) throws SQLException {
        String sql = "{call sp_eliminar_material(?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuario);
            cs.setInt(2, idPersona);
            cs.setString(3, idMaterial.strip());

            cs.executeUpdate();
        }
    }

    /**
     * Confirma la eliminación definitiva del historial y del material.
     */
    public void eliminarHistorialMaterial(
            int idUsuario,
            int idPersona,
            String idMaterial
    ) throws SQLException {
        String sql = "{call sp_eliminar_historial_material(?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuario);
            cs.setInt(2, idPersona);
            cs.setString(3, idMaterial.strip());

            cs.executeUpdate();
        }
    }

    /**
     * Lista las notificaciones vigentes del rol del usuario autenticado.
     */
    public List<NotificacionItem> listarNotificaciones(int idUsuario) throws SQLException {
        List<NotificacionItem> lista = new ArrayList<>();
        String sql = "{call sp_listar_notificaciones(?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuario);

            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    Timestamp fechaEvento = rs.getTimestamp("fecha_evento");
                    Timestamp fechaLectura = rs.getTimestamp("fecha_lectura");
                    Timestamp fechaHistorialBorrado = rs.getTimestamp("fecha_historial_borrado");
                    lista.add(new NotificacionItem(
                            rs.getInt("id_notificacion"),
                            rs.getString("tipo"),
                            rs.getInt("id_usuario_elimino"),
                            rs.getString("usuario_elimino"),
                            rs.getString("rol_usuario_elimino"),
                            rs.getInt("id_persona_elimino"),
                            rs.getString("nombre_persona_elimino"),
                            rs.getString("id_material_eliminado"),
                            rs.getString("nombre_material_eliminado"),
                            rs.getString("detalle"),
                            rs.getString("desglose_movimientos"),
                            rs.getBoolean("historial_borrado"),
                            fechaHistorialBorrado != null ? fechaHistorialBorrado.toLocalDateTime() : null,
                            fechaEvento != null ? fechaEvento.toLocalDateTime() : null,
                            rs.getBoolean("leido"),
                            fechaLectura != null ? fechaLectura.toLocalDateTime() : null
                    ));
                }
            }
        }
        return lista;
    }

    /**
     * Marca como leída una notificación del rol del usuario autenticado.
     */
    public void marcarNotificacionLeida(int idUsuario, int idNotificacion) throws SQLException {
        String sql = "{call sp_marcar_notificacion_leida(?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuario);
            cs.setInt(2, idNotificacion);

            cs.executeUpdate();
        }
    }

    /**
     * Oculta del panel una notificación revisada, conservando la auditoría.
     */
    public void eliminarNotificacion(int idUsuario, int idNotificacion) throws SQLException {
        String sql = "{call sp_eliminar_notificacion(?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idUsuario);
            cs.setInt(2, idNotificacion);

            cs.executeUpdate();
        }
    }
}
