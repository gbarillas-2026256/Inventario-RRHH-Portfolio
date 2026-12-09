package org.gbarillas.inventariorrhh.repository;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.BitacoraItem;
import org.gbarillas.inventariorrhh.model.DetalleIngresoItem;
import org.gbarillas.inventariorrhh.model.DetalleSolicitudItem;
import org.gbarillas.inventariorrhh.model.DevolucionProveedorItem;
import org.gbarillas.inventariorrhh.model.DocumentoSolicitudItem;
import org.gbarillas.inventariorrhh.model.ExtravioItem;
import org.gbarillas.inventariorrhh.model.IngresoItem;
import org.gbarillas.inventariorrhh.model.ProveedorItem;
import org.gbarillas.inventariorrhh.model.SolicitudCompraItem;

/** Acceso a datos del modulo de compras, ingresos, devoluciones y bitacora. */
public class ComprasRepository {

    private final Db db;

    public ComprasRepository(Db db) {
        this.db = db;
    }

    public List<ProveedorItem> listarProveedores(int idUsuario) throws SQLException {
        List<ProveedorItem> lista = new ArrayList<>();
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_listar_proveedores(?)}")) {
            cs.setInt(1, idUsuario);
            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    lista.add(new ProveedorItem(
                            rs.getInt("id_proveedor"),
                            rs.getString("nombre"),
                            rs.getString("contacto"),
                            rs.getString("telefono"),
                            rs.getString("correo"),
                            rs.getString("direccion"),
                            rs.getBoolean("activo"),
                            fechaHora(rs, "fecha_creacion")));
                }
            }
        }
        return lista;
    }

    public int crearProveedor(int idUsuario, int idPersona, String nombre, String contacto,
                              String telefono, String correo, String direccion) throws SQLException {
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_crear_proveedor(?,?,?,?,?,?,?,?)}")) {
            cs.setInt(1, idUsuario);
            cs.setInt(2, idPersona);
            cs.setString(3, nombre);
            cs.setString(4, contacto);
            cs.setString(5, telefono);
            cs.setString(6, correo);
            cs.setString(7, direccion);
            cs.registerOutParameter(8, Types.INTEGER);
            cs.execute();
            return cs.getInt(8);
        }
    }

    public int crearSolicitud(int idUsuario, int idPersona, Integer idProveedor,
                              String solicitadoA, String observaciones, boolean solicitado,
                              String lineasJson) throws SQLException {
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_crear_solicitud_compra(?,?,?,?,?,?,?,?)}")) {
            cs.setInt(1, idUsuario);
            cs.setInt(2, idPersona);
            if (idProveedor == null) {
                cs.setNull(3, Types.INTEGER);
            } else {
                cs.setInt(3, idProveedor);
            }
            cs.setString(4, solicitadoA);
            cs.setString(5, observaciones);
            cs.setBoolean(6, solicitado);
            cs.setString(7, lineasJson);
            cs.registerOutParameter(8, Types.INTEGER);
            cs.execute();
            return cs.getInt(8);
        }
    }

    public List<SolicitudCompraItem> listarSolicitudes(int idUsuario) throws SQLException {
        List<SolicitudCompraItem> lista = new ArrayList<>();
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_listar_solicitudes_compra(?)}")) {
            cs.setInt(1, idUsuario);
            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    lista.add(new SolicitudCompraItem(
                            rs.getInt("id_solicitud_compra"),
                            fechaHora(rs, "fecha_solicitud"),
                            rs.getInt("id_usuario"),
                            rs.getString("usuario"),
                            rs.getInt("id_persona"),
                            rs.getString("nombre_completo"),
                            enteroNulo(rs, "id_proveedor"),
                            rs.getString("proveedor"),
                            rs.getString("solicitado_a"),
                            rs.getBoolean("solicitado"),
                            rs.getString("observaciones"),
                            rs.getString("estado"),
                            rs.getInt("lineas"),
                            rs.getInt("total_solicitado"),
                            rs.getInt("total_recibido")));
                }
            }
        }
        return lista;
    }

    public List<DetalleSolicitudItem> listarDetalleSolicitud(int idUsuario, int idSolicitud) throws SQLException {
        List<DetalleSolicitudItem> lista = new ArrayList<>();
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_listar_detalle_solicitud(?,?)}")) {
            cs.setInt(1, idUsuario);
            cs.setInt(2, idSolicitud);
            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    lista.add(new DetalleSolicitudItem(
                            rs.getInt("id_detalle_solicitud"),
                            rs.getInt("id_solicitud_compra"),
                            rs.getString("id_material"),
                            rs.getString("nombre_material"),
                            rs.getInt("cantidad_solicitada"),
                            rs.getString("marca"),
                            rs.getInt("cantidad_recibida"),
                            rs.getInt("cantidad_pendiente")));
                }
            }
        }
        return lista;
    }

    public int adjuntarDocumento(int idUsuario, int idPersona, int idSolicitud,
                                 String tipoDocumento, String nombreArchivo, String tipoMime,
                                 int tamanoBytes, String hashSha256, byte[] contenido) throws SQLException {
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_adjuntar_documento_solicitud(?,?,?,?,?,?,?,?,?,?)}")) {
            cs.setInt(1, idUsuario);
            cs.setInt(2, idPersona);
            cs.setInt(3, idSolicitud);
            cs.setString(4, tipoDocumento);
            cs.setString(5, nombreArchivo);
            cs.setString(6, tipoMime);
            cs.setInt(7, tamanoBytes);
            cs.setString(8, hashSha256);
            cs.setBytes(9, contenido);
            cs.registerOutParameter(10, Types.INTEGER);
            cs.execute();
            return cs.getInt(10);
        }
    }

    public List<DocumentoSolicitudItem> listarDocumentos(int idUsuario, int idSolicitud) throws SQLException {
        List<DocumentoSolicitudItem> lista = new ArrayList<>();
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_listar_documentos_solicitud(?,?)}")) {
            cs.setInt(1, idUsuario);
            cs.setInt(2, idSolicitud);
            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    lista.add(new DocumentoSolicitudItem(
                            rs.getInt("id_documento"),
                            rs.getInt("id_solicitud_compra"),
                            rs.getString("tipo_documento"),
                            rs.getString("nombre_archivo"),
                            rs.getString("tipo_mime"),
                            rs.getInt("tamano_bytes"),
                            rs.getString("hash_sha256"),
                            fechaHora(rs, "fecha_carga")));
                }
            }
        }
        return lista;
    }

    public byte[] obtenerDocumento(int idUsuario, int idDocumento) throws SQLException {
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_obtener_documento_solicitud(?,?)}")) {
            cs.setInt(1, idUsuario);
            cs.setInt(2, idDocumento);
            try (ResultSet rs = cs.executeQuery()) {
                if (rs.next()) {
                    return rs.getBytes("contenido");
                }
            }
        }
        return null;
    }

    public int registrarIngreso(int idUsuario, int idPersona, int idSolicitud,
                                String observaciones, String lineasJson) throws SQLException {
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_registrar_ingreso(?,?,?,?,?,?)}")) {
            cs.setInt(1, idUsuario);
            cs.setInt(2, idPersona);
            cs.setInt(3, idSolicitud);
            cs.setString(4, observaciones);
            cs.setString(5, lineasJson);
            cs.registerOutParameter(6, Types.INTEGER);
            cs.execute();
            return cs.getInt(6);
        }
    }

    public List<IngresoItem> listarIngresos(int idUsuario) throws SQLException {
        List<IngresoItem> lista = new ArrayList<>();
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_listar_ingresos(?)}")) {
            cs.setInt(1, idUsuario);
            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    lista.add(new IngresoItem(
                            rs.getInt("id_ingreso"),
                            rs.getInt("id_solicitud_compra"),
                            fechaHora(rs, "fecha_ingreso"),
                            rs.getInt("id_usuario"),
                            rs.getString("usuario"),
                            rs.getInt("id_persona"),
                            rs.getString("nombre_completo"),
                            rs.getString("observaciones"),
                            enteroNulo(rs, "id_proveedor"),
                            rs.getString("proveedor"),
                            rs.getString("solicitado_a"),
                            rs.getInt("lineas"),
                            rs.getInt("total_recibido")));
                }
            }
        }
        return lista;
    }

    public List<DetalleIngresoItem> listarDetalleIngreso(int idUsuario, int idIngreso) throws SQLException {
        List<DetalleIngresoItem> lista = new ArrayList<>();
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_listar_detalle_ingreso(?,?)}")) {
            cs.setInt(1, idUsuario);
            cs.setInt(2, idIngreso);
            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    lista.add(new DetalleIngresoItem(
                            rs.getInt("id_detalle_ingreso"),
                            rs.getInt("id_ingreso"),
                            enteroNulo(rs, "id_detalle_solicitud"),
                            rs.getString("id_material"),
                            rs.getString("nombre_material"),
                            rs.getInt("cantidad"),
                            rs.getString("estado_material"),
                            rs.getBoolean("material_adicional"),
                            rs.getString("observaciones"),
                            rs.getInt("cantidad_devuelta"),
                            rs.getInt("cantidad_disponible_devolver")));
                }
            }
        }
        return lista;
    }

    public int registrarDevolucion(int idUsuario, int idPersona, int idDetalleIngreso,
                                   int cantidad, String motivo) throws SQLException {
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_registrar_devolucion_proveedor(?,?,?,?,?,?)}")) {
            cs.setInt(1, idUsuario);
            cs.setInt(2, idPersona);
            cs.setInt(3, idDetalleIngreso);
            cs.setInt(4, cantidad);
            cs.setString(5, motivo);
            cs.registerOutParameter(6, Types.INTEGER);
            cs.execute();
            return cs.getInt(6);
        }
    }

    public List<DevolucionProveedorItem> listarDevoluciones(int idUsuario) throws SQLException {
        List<DevolucionProveedorItem> lista = new ArrayList<>();
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_listar_devoluciones_proveedor(?)}")) {
            cs.setInt(1, idUsuario);
            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    lista.add(new DevolucionProveedorItem(
                            rs.getInt("id_devolucion"),
                            fechaHora(rs, "fecha_devolucion"),
                            rs.getInt("id_usuario"),
                            rs.getString("usuario"),
                            rs.getInt("id_persona"),
                            rs.getString("nombre_completo"),
                            enteroNulo(rs, "id_proveedor"),
                            rs.getString("proveedor"),
                            rs.getString("proveedor_texto"),
                            rs.getInt("id_detalle_ingreso"),
                            rs.getString("id_material"),
                            rs.getString("nombre_material"),
                            rs.getInt("cantidad"),
                            rs.getString("motivo")));
                }
            }
        }
        return lista;
    }

    public List<BitacoraItem> listarBitacora(int idUsuario, String modulo,
                                             LocalDate desde, LocalDate hasta) throws SQLException {
        List<BitacoraItem> lista = new ArrayList<>();
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_listar_bitacora(?,?,?,?)}")) {
            cs.setInt(1, idUsuario);
            cs.setString(2, modulo);
            if (desde == null) {
                cs.setNull(3, Types.DATE);
            } else {
                cs.setDate(3, java.sql.Date.valueOf(desde));
            }
            if (hasta == null) {
                cs.setNull(4, Types.DATE);
            } else {
                cs.setDate(4, java.sql.Date.valueOf(hasta));
            }
            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    lista.add(new BitacoraItem(
                            rs.getLong("id_bitacora"),
                            fechaHora(rs, "fecha"),
                            rs.getInt("id_usuario"),
                            rs.getString("usuario"),
                            enteroNulo(rs, "id_persona"),
                            rs.getString("nombre_completo"),
                            rs.getString("modulo"),
                            rs.getString("accion"),
                            rs.getString("entidad"),
                            rs.getString("id_entidad"),
                            rs.getString("detalle"),
                            rs.getString("resultado")));
                }
            }
        }
        return lista;
    }

    public List<ExtravioItem> listarExtravios(int idUsuario, LocalDate desde, LocalDate hasta) throws SQLException {
        List<ExtravioItem> lista = new ArrayList<>();
        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall("{call sp_listar_extravios(?,?,?)}")) {
            cs.setInt(1, idUsuario);
            if (desde == null) {
                cs.setNull(2, Types.DATE);
            } else {
                cs.setDate(2, java.sql.Date.valueOf(desde));
            }
            if (hasta == null) {
                cs.setNull(3, Types.DATE);
            } else {
                cs.setDate(3, java.sql.Date.valueOf(hasta));
            }
            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    lista.add(new ExtravioItem(
                            rs.getInt("id_detalle"),
                            rs.getInt("id_visita"),
                            fechaHora(rs, "fecha_visita"),
                            rs.getString("empleado_id"),
                            rs.getString("empleado"),
                            rs.getString("id_material"),
                            rs.getString("nombre_material"),
                            rs.getInt("cantidad"),
                            rs.getString("numero_denuncia"),
                            rs.getString("observaciones"),
                            rs.getInt("id_usuario"),
                            rs.getString("usuario"),
                            rs.getInt("id_persona"),
                            rs.getString("nombre_completo")));
                }
            }
        }
        return lista;
    }

    private static LocalDateTime fechaHora(ResultSet rs, String columna) throws SQLException {
        java.sql.Timestamp ts = rs.getTimestamp(columna);
        return ts == null ? null : ts.toLocalDateTime();
    }

    private static Integer enteroNulo(ResultSet rs, String columna) throws SQLException {
        int valor = rs.getInt(columna);
        return rs.wasNull() ? null : valor;
    }
}
