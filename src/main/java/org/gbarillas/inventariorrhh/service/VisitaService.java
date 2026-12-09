package org.gbarillas.inventariorrhh.service;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.ComprobanteDocumento;
import org.gbarillas.inventariorrhh.model.DetalleVisitaItem;
import org.gbarillas.inventariorrhh.model.EmpleadoSugerido;
import org.gbarillas.inventariorrhh.model.TipoMovimiento;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.model.VisitaResumen;
import org.gbarillas.inventariorrhh.repository.VisitaRepository;
import org.gbarillas.inventariorrhh.util.ComprobanteTemporal;

/**
 * Servicio de lógica de negocio para la captura y confirmación de visitas,
 * entregas, extravíos, comprobantes firmados y emisión de carnets.
 */
public class VisitaService {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9A-Fa-f]{8}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{12}$"
    );

    private static final int MAX_EMPLEADO_ID = 20;
    private static final int MAX_NOMBRE_PARTE = 60;
    private static final int MAX_UBICACION = 255;
    private static final int MAX_TELEFONO = 20;
    private static final int MAX_MATERIAL_ID = 30;
    private static final int MAX_DENUNCIA = 50;
    private static final int MAX_OBSERVACIONES = 255;
    private static final int MAX_CODIGO_CARNET = 60;
    private static final int MAX_COMPROBANTE_BYTES = 2 * 1024 * 1024; // 2 MB

    private final VisitaRepository visitaRepository;

    public VisitaService(Db db) {
        this.visitaRepository = new VisitaRepository(db);
    }

    /**
     * Busca la visita más reciente de un ID de empleado para autocompletar el formulario.
     */
    public Optional<EmpleadoSugerido> buscarSugerenciaEmpleado(String empleadoId) throws SQLException {
        if (empleadoId == null || empleadoId.isBlank()) {
            return Optional.empty();
        }
        return visitaRepository.buscarUltimaVisitaEmpleado(empleadoId.strip());
    }

    /**
     * Variante para la sesion activa: en modo de prueba no revela datos
     * historicos de empleados.
     */
    public Optional<EmpleadoSugerido> buscarSugerenciaEmpleado(String empleadoId, UserSession session)
            throws SQLException {
        if (session != null && session.isMasked()) {
            return Optional.empty();
        }
        return buscarSugerenciaEmpleado(empleadoId);
    }

    /**
     * Busca visitas registradas en un rango de fechas con texto de búsqueda opcional.
     */
    public List<VisitaResumen> buscarVisitas(LocalDate fechaInicio, LocalDate fechaFin, String busqueda) throws SQLException {
        if (fechaInicio == null) fechaInicio = LocalDate.now();
        if (fechaFin == null) fechaFin = LocalDate.now();
        if (fechaFin.isBefore(fechaInicio)) {
            LocalDate tmp = fechaInicio;
            fechaInicio = fechaFin;
            fechaFin = tmp;
        }
        return visitaRepository.buscarVisitas(fechaInicio, fechaFin, busqueda);
    }

    /**
     * Variante para la sesion activa: en modo de prueba la busqueda de visitas
     * queda vacia.
     */
    public List<VisitaResumen> buscarVisitas(LocalDate fechaInicio, LocalDate fechaFin, String busqueda,
                                             UserSession session) throws SQLException {
        if (session != null && session.isMasked()) {
            return List.of();
        }
        return buscarVisitas(fechaInicio, fechaFin, busqueda);
    }

    /**
     * Valida (extensión, magic bytes y tamaño <= 2 MB) y adjunta el comprobante firmado a una visita.
     */
    public int adjuntarComprobante(
            UserSession session,
            int idVisita,
            String nombreArchivo,
            byte[] imagenBytes
    ) throws ValidationException, SQLException {
        if (session == null || session.getPersonId() == null) {
            throw new ValidationException("No hay una sesión activa vinculada a una persona de atención.");
        }
        if (idVisita <= 0) {
            throw new ValidationException("Debe seleccionar una visita válida.");
        }
        if (nombreArchivo == null || nombreArchivo.isBlank()) {
            throw new ValidationException("El nombre del archivo es obligatorio.");
        }
        if (imagenBytes == null || imagenBytes.length == 0) {
            throw new ValidationException("El archivo seleccionado está vacío.");
        }
        if (imagenBytes.length > MAX_COMPROBANTE_BYTES) {
            throw new ValidationException("El archivo excede el tamaño máximo permitido de 2 MB (tamaño: "
                    + (imagenBytes.length / 1024) + " KB).");
        }

        String nombreLimpio = ComprobanteTemporal.sanitizarNombreArchivo(nombreArchivo);
        String lowerName = nombreLimpio.toLowerCase();
        String mimePorExtension;
        if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) {
            mimePorExtension = "image/jpeg";
        } else if (lowerName.endsWith(".png")) {
            mimePorExtension = "image/png";
        } else {
            throw new ValidationException("Formato no admitido. El comprobante debe ser una imagen JPG o PNG.");
        }

        String mimeReal = ComprobanteTemporal.detectarMimePorMagicBytes(imagenBytes);
        if (mimeReal == null) {
            throw new ValidationException(
                    "El archivo seleccionado no es una imagen JPG o PNG válida (encabezado binario inválido).");
        }
        if (!mimeReal.equals(mimePorExtension)) {
            throw new ValidationException(
                    "La extensión del archivo no coincide con su contenido real (" + mimeReal + ").");
        }

        return visitaRepository.adjuntarComprobante(
                idVisita,
                nombreLimpio,
                mimeReal,
                imagenBytes,
                session.getIdUser(),
                session.getPersonId()
        );
    }

    /**
     * Obtiene el documento de comprobante firmado adjunto a una visita registrada.
     */
    public Optional<ComprobanteDocumento> obtenerComprobanteVisita(int idVisita) throws ValidationException, SQLException {
        if (idVisita <= 0) {
            throw new ValidationException("Debe especificar un ID de visita válido.");
        }
        return visitaRepository.obtenerComprobanteVisita(idVisita);
    }

    /**
     * Variante para la sesion activa: en modo de prueba no entrega comprobantes
     * de visitas reales.
     */
    public Optional<ComprobanteDocumento> obtenerComprobanteVisita(int idVisita, UserSession session)
            throws ValidationException, SQLException {
        if (idVisita <= 0) {
            throw new ValidationException("Debe especificar un ID de visita válido.");
        }
        if (session != null && session.isMasked()) {
            return Optional.empty();
        }
        return visitaRepository.obtenerComprobanteVisita(idVisita);
    }

    /**
     * Valida la visita completa (incluidas longitudes de columna y UUID) y la registra en MySQL
     * de forma transaccional e idempotente.
     */
    public int registrarVisita(
            UserSession session,
            String uuidOperacion,
            String empleadoId,
            String renglon,
            String nombre1,
            String nombre2,
            String apellido1,
            String apellido2,
            String ubicacionFisica,
            String telefono,
            List<DetalleVisitaItem> lineas
    ) throws ValidationException, SQLException {

        if (session == null || session.getPersonId() == null) {
            throw new ValidationException("No hay una sesión activa válida con persona asociada.");
        }

        if (uuidOperacion == null || !UUID_PATTERN.matcher(uuidOperacion.strip()).matches()) {
            throw new ValidationException("El identificador único de operación (UUID) no es válido.");
        }

        String empClean = validarObligatorioYLongitud(empleadoId, "El ID del empleado", MAX_EMPLEADO_ID);

        if (renglon == null || !renglon.strip().matches("^[0-9]{3}$")) {
            throw new ValidationException("El renglón debe tener 3 dígitos numéricos (ej. 011, 022, 029, 031).");
        }

        String nom1Clean = validarObligatorioYLongitud(nombre1, "El primer nombre del empleado", MAX_NOMBRE_PARTE);
        String nom2Clean = validarOpcionalYLongitud(nombre2, "El segundo nombre del empleado", MAX_NOMBRE_PARTE);
        String ape1Clean = validarObligatorioYLongitud(apellido1, "El primer apellido del empleado", MAX_NOMBRE_PARTE);
        String ape2Clean = validarOpcionalYLongitud(apellido2, "El segundo apellido del empleado", MAX_NOMBRE_PARTE);
        String ubicClean = validarObligatorioYLongitud(ubicacionFisica, "La ubicación física", MAX_UBICACION);
        String telClean = validarOpcionalYLongitud(telefono, "El teléfono", MAX_TELEFONO);

        if (lineas == null || lineas.isEmpty()) {
            throw new ValidationException("Debe agregar al menos un material o carné a la visita.");
        }

        // Validaciones estrictas por cada línea
        for (int i = 0; i < lineas.size(); i++) {
            DetalleVisitaItem linea = lineas.get(i);
            int numLinea = i + 1;

            if (linea.getIdMaterial() == null || linea.getIdMaterial().isBlank()) {
                throw new ValidationException("Línea " + numLinea + ": El código de material es obligatorio.");
            }
            if (linea.getIdMaterial().strip().length() > MAX_MATERIAL_ID) {
                throw new ValidationException("Línea " + numLinea + ": El código de material supera " + MAX_MATERIAL_ID + " caracteres.");
            }
            if (linea.getTipoMovimiento() == null) {
                throw new ValidationException("Línea " + numLinea + ": El tipo de movimiento es obligatorio.");
            }
            if (linea.getCantidad() <= 0) {
                throw new ValidationException("Línea " + numLinea + ": La cantidad debe ser mayor a 0.");
            }
            if (linea.getObservaciones() != null && linea.getObservaciones().strip().length() > MAX_OBSERVACIONES) {
                throw new ValidationException("Línea " + numLinea + ": Las observaciones superan " + MAX_OBSERVACIONES + " caracteres.");
            }

            if (linea.getTipoMovimiento() == TipoMovimiento.EXTRAVIO) {
                if (linea.getNumeroDenuncia() == null || linea.getNumeroDenuncia().isBlank()) {
                    throw new ValidationException("Línea " + numLinea + " (" + linea.getNombreMaterial() + "): "
                            + "Por extravío es obligatorio ingresar el número de denuncia.");
                }
                if (linea.getNumeroDenuncia().strip().length() > MAX_DENUNCIA) {
                    throw new ValidationException("Línea " + numLinea + ": El número de denuncia supera " + MAX_DENUNCIA + " caracteres.");
                }
            }

            if (linea.isEsCarnet() && linea.getTipoMovimiento() == TipoMovimiento.ENTREGA) {
                if (linea.getCantidad() != 1) {
                    throw new ValidationException("Línea " + numLinea + ": Cada entrega de carné debe ser exactamente de 1 unidad.");
                }
                if (linea.getCodigoCarnet() == null || linea.getCodigoCarnet().isBlank()) {
                    throw new ValidationException("Línea " + numLinea + " (" + linea.getNombreMaterial() + "): "
                            + "Debe ingresar el código único del carné entregado.");
                }
                if (linea.getCodigoCarnet().strip().length() > MAX_CODIGO_CARNET) {
                    throw new ValidationException("Línea " + numLinea + ": El código del carné supera " + MAX_CODIGO_CARNET + " caracteres.");
                }
                if (linea.getIdPersonaImpresion() == null) {
                    throw new ValidationException("Línea " + numLinea + " (" + linea.getNombreMaterial() + "): "
                            + "Debe seleccionar quién imprimió el carné.");
                }
            }
        }

        String jsonLineas = serializarLineasAJson(lineas);

        return visitaRepository.registrarVisitaIdempotente(
                uuidOperacion.strip(),
                session.getIdUser(),
                session.getPersonId(),
                empClean,
                renglon.strip(),
                nom1Clean,
                nom2Clean,
                ape1Clean,
                ape2Clean,
                ubicClean,
                telClean,
                jsonLineas
        );
    }

    /**
     * Serializa la lista de líneas al formato JSON esperado por {@code json_table()} en MySQL.
     */
    public static String serializarLineasAJson(List<DetalleVisitaItem> lineas) {
        StringBuilder sb = new StringBuilder();
        sb.append('[');
        for (int i = 0; i < lineas.size(); i++) {
            if (i > 0) sb.append(',');
            DetalleVisitaItem l = lineas.get(i);
            sb.append('{');
            sb.append("\"id_material\":").append(jsonString(l.getIdMaterial())).append(',');
            sb.append("\"tipo_movimiento\":").append(jsonString(l.getTipoMovimiento().getDbValue())).append(',');
            sb.append("\"cantidad\":").append(l.getCantidad()).append(',');
            // MySQL solo admite numero_denuncia cuando el tipo es EXTRAVIO; para el resto debe ser null
            String denuncia = (l.getTipoMovimiento() == TipoMovimiento.EXTRAVIO) ? l.getNumeroDenuncia() : null;
            sb.append("\"numero_denuncia\":").append(jsonString(denuncia)).append(',');
            sb.append("\"id_detalle_origen\":null,");
            sb.append("\"observaciones\":").append(jsonString(l.getObservaciones())).append(',');
            sb.append("\"codigo_carnet\":").append(jsonString(l.getCodigoCarnet())).append(',');
            sb.append("\"id_persona_impresion\":").append(l.getIdPersonaImpresion() != null ? l.getIdPersonaImpresion() : "null");
            sb.append('}');
        }
        sb.append(']');
        return sb.toString();
    }

    private static String jsonString(String val) {
        if (val == null || val.isBlank()) {
            return "null";
        }
        String trimmed = val.strip();
        StringBuilder out = new StringBuilder(trimmed.length() + 4);
        out.append('"');
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
        return out.toString();
    }

    private static String validarObligatorioYLongitud(String valor, String etiqueta, int maxLen) throws ValidationException {
        if (valor == null || valor.isBlank()) {
            throw new ValidationException(etiqueta + " es obligatorio.");
        }
        String clean = valor.strip();
        if (clean.length() > maxLen) {
            throw new ValidationException(etiqueta + " no puede superar los " + maxLen + " caracteres.");
        }
        return clean;
    }

    private static String validarOpcionalYLongitud(String valor, String etiqueta, int maxLen) throws ValidationException {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String clean = valor.strip();
        if (clean.length() > maxLen) {
            throw new ValidationException(etiqueta + " no puede superar los " + maxLen + " caracteres.");
        }
        return clean;
    }

    public static class ValidationException extends Exception {
        public ValidationException(String message) {
            super(message);
        }
    }
}
