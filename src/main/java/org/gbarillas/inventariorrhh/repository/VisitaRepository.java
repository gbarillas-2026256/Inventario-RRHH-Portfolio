package org.gbarillas.inventariorrhh.repository;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.ComprobanteDocumento;
import org.gbarillas.inventariorrhh.model.EmpleadoSugerido;
import org.gbarillas.inventariorrhh.model.VisitaResumen;

/**
 * Acceso a datos para el registro de visitas, consultas de empleados recientes
 * y despacho transaccional idempotente.
 */
public class VisitaRepository {

    private final Db db;

    public VisitaRepository(Db db) {
        this.db = db;
    }

    /**
     * Consulta la vista v_ultima_visita_empleado para sugerir datos
     * del empleado al escribir su ID manual.
     */
    public Optional<EmpleadoSugerido> buscarUltimaVisitaEmpleado(String empleadoId) throws SQLException {
        String sql = "SELECT empleado_id, nombre_1, nombre_2, apellido_1, apellido_2, " +
                     "       ubicacion_fisica, telefono " +
                     "FROM v_ultima_visita_empleado WHERE empleado_id = ?";

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, empleadoId.strip());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new EmpleadoSugerido(
                            rs.getString("empleado_id"),
                            rs.getString("nombre_1"),
                            rs.getString("nombre_2"),
                            rs.getString("apellido_1"),
                            rs.getString("apellido_2"),
                            rs.getString("ubicacion_fisica"),
                            rs.getString("telefono")
                    ));
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Registra la visita completa de forma idempotente mediante sp_registrar_visita_idempotente.
     * Retorna el id_visita generado o confirmado por MySQL.
     */
    public int registrarVisitaIdempotente(
            String uuidOperacion,
            int idUsuario,
            int idPersona,
            String empleadoId,
            String renglon,
            String nombre1,
            String nombre2,
            String apellido1,
            String apellido2,
            String ubicacionFisica,
            String telefono,
            String lineasJson
    ) throws SQLException {
        String sql = "{call sp_registrar_visita_idempotente(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setString(1, uuidOperacion);
            cs.setInt(2, idUsuario);
            cs.setInt(3, idPersona);
            cs.setString(4, empleadoId);
            cs.setString(5, renglon);
            cs.setString(6, nombre1);
            cs.setString(7, nombre2);
            cs.setString(8, apellido1);
            cs.setString(9, apellido2);
            cs.setString(10, ubicacionFisica);
            cs.setString(11, telefono);
            cs.setString(12, lineasJson);
            cs.registerOutParameter(13, Types.INTEGER);

            cs.executeUpdate();
            return cs.getInt(13);
        }
    }

    /**
     * Busca visitas registradas usando sp_buscar_visitas.
     */
    public List<VisitaResumen> buscarVisitas(LocalDate fechaInicio, LocalDate fechaFin, String busqueda) throws SQLException {
        List<VisitaResumen> resultados = new ArrayList<>();
        String sql = "{call sp_buscar_visitas(?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setDate(1, java.sql.Date.valueOf(fechaInicio));
            cs.setDate(2, java.sql.Date.valueOf(fechaFin));
            cs.setString(3, (busqueda != null && !busqueda.isBlank()) ? busqueda.strip() : null);

            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    LocalDateTime fecha = rs.getTimestamp("fecha_visita").toLocalDateTime();
                    resultados.add(new VisitaResumen(
                            rs.getInt("id_visita"),
                            fecha,
                            rs.getString("empleado_id"),
                            rs.getString("renglon"),
                            rs.getString("nombre_1"),
                            rs.getString("nombre_2"),
                            rs.getString("apellido_1"),
                            rs.getString("apellido_2"),
                            rs.getString("ubicacion_fisica"),
                            rs.getString("telefono"),
                            rs.getString("atendio"),
                            rs.getBoolean("tiene_comprobante"),
                            rs.getString("codigos_carnet")
                    ));
                }
            }
        }
        return resultados;
    }

    /**
     * Adjunta un comprobante escaneado/fotografiado (JPG o PNG <= 2 MB) a una visita.
     * Invoca el procedimiento seguro sp_adjuntar_comprobante.
     */
    public int adjuntarComprobante(
            int idVisita,
            String nombreArchivo,
            String tipoMime,
            byte[] imagenBytes,
            int idUsuario,
            int idPersona
    ) throws SQLException {
        if (idVisita <= 0) {
            throw new IllegalArgumentException("El ID de la visita no es válido.");
        }
        if (nombreArchivo == null || nombreArchivo.isBlank()) {
            throw new IllegalArgumentException("El nombre del archivo es obligatorio.");
        }
        if (tipoMime == null || (!tipoMime.equals("image/jpeg") && !tipoMime.equals("image/png"))) {
            throw new IllegalArgumentException("Solo se permiten comprobantes en formato JPEG o PNG.");
        }
        if (imagenBytes == null || imagenBytes.length == 0 || imagenBytes.length > 2097152) {
            throw new IllegalArgumentException("La imagen del comprobante debe pesar entre 1 byte y 2 MB.");
        }

        // Cálculo del hash SHA-256 en minúsculas exigido por la restricción ck_visita_documento_hash
        String hashSha256;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(imagenBytes);
            StringBuilder sb = new StringBuilder(64);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            hashSha256 = sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("Algoritmo SHA-256 no disponible en la JVM.", e);
        }

        String sql = "{call sp_adjuntar_comprobante(?, ?, ?, ?, ?, ?, ?, ?, ?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idVisita);
            cs.setString(2, nombreArchivo.strip());
            cs.setString(3, tipoMime);
            cs.setInt(4, imagenBytes.length);
            cs.setString(5, hashSha256);
            cs.setBytes(6, imagenBytes);
            cs.setInt(7, idUsuario);
            cs.setInt(8, idPersona);
            cs.registerOutParameter(9, Types.INTEGER);

            cs.executeUpdate();
            return cs.getInt(9);
        }
    }

    /**
     * Consulta las visitas que aún no cuentan con comprobante firmado adjunto desde la vista v_visitas_pendientes_firma.
     */
    public List<VisitaResumen> listarVisitasPendientesFirma() throws SQLException {
        List<VisitaResumen> resultados = new ArrayList<>();
        String sql = "SELECT id_visita, fecha_visita, empleado_id, nombre_1, nombre_2, apellido_1, apellido_2 " +
                     "FROM v_visitas_pendientes_firma ORDER BY fecha_visita DESC";

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                LocalDateTime fecha = rs.getTimestamp("fecha_visita").toLocalDateTime();
                resultados.add(new VisitaResumen(
                        rs.getInt("id_visita"),
                        fecha,
                        rs.getString("empleado_id"),
                        "—",
                        rs.getString("nombre_1"),
                        rs.getString("nombre_2"),
                        rs.getString("apellido_1"),
                        rs.getString("apellido_2"),
                        "—",
                        "—",
                        "—",
                        false,
                        null
                ));
            }
        }
        return resultados;
    }

    /**
     * Obtiene el documento de comprobante firmado más reciente de una visita.
     */
    public Optional<ComprobanteDocumento> obtenerComprobanteVisita(int idVisita) throws SQLException {
        String sql = "{call sp_obtener_comprobante_visita(?)}";

        try (Connection conn = db.getConnection();
             CallableStatement cs = conn.prepareCall(sql)) {

            cs.setInt(1, idVisita);

            try (ResultSet rs = cs.executeQuery()) {
                if (rs.next()) {
                    LocalDateTime fechaSubida = rs.getTimestamp("fecha_subida").toLocalDateTime();
                    return Optional.of(new ComprobanteDocumento(
                            rs.getInt("id_documento"),
                            rs.getInt("id_visita"),
                            rs.getString("nombre_archivo"),
                            rs.getString("tipo_mime"),
                            rs.getInt("tamano_bytes"),
                            rs.getString("hash_sha256"),
                            rs.getBytes("imagen"),
                            fechaSubida
                    ));
                }
            }
        }
        return Optional.empty();
    }
}
