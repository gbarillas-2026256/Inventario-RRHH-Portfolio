package org.gbarillas.inventariorrhh.service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.gbarillas.inventariorrhh.model.BitacoraItem;
import org.gbarillas.inventariorrhh.model.DetalleIngresoItem;
import org.gbarillas.inventariorrhh.model.DetalleSolicitudItem;
import org.gbarillas.inventariorrhh.model.DevolucionProveedorItem;
import org.gbarillas.inventariorrhh.model.DocumentoSolicitudItem;
import org.gbarillas.inventariorrhh.model.ExtravioItem;
import org.gbarillas.inventariorrhh.model.IngresoItem;
import org.gbarillas.inventariorrhh.model.LineaIngresoDraft;
import org.gbarillas.inventariorrhh.model.LineaSolicitudDraft;
import org.gbarillas.inventariorrhh.model.ProveedorItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.SolicitudCompraItem;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.repository.ComprasRepository;

/** Reglas de negocio y serializacion del modulo de compras. */
public class ComprasService {

    public static final int MAX_ARCHIVO_BYTES = 2 * 1024 * 1024;
    private static final int MAX_NOMBRE = 100;
    private static final int MAX_TEXTO = 255;
    private static final int MAX_ARCHIVO_NOMBRE = 120;

    private final ComprasRepository repository;

    public ComprasService(ComprasRepository repository) {
        this.repository = repository;
    }

    public List<ProveedorItem> listarProveedores(UserSession session)
            throws SQLException, ValidationException {
        UserSession s = sesionValida(session);
        if (s.isMasked()) {
            return List.of();
        }
        return repository.listarProveedores(s.getIdUser());
    }

    public int crearProveedor(UserSession session, String nombre, String contacto,
                              String telefono, String correo, String direccion)
            throws SQLException, ValidationException {
        UserSession s = sesionValida(session);
        exigirGestion(s, "crear proveedores");
        int idPersona = exigirPersona(s);
        String nombreLimpio = obligatorio(nombre, "El nombre del proveedor", MAX_NOMBRE);
        return repository.crearProveedor(
                s.getIdUser(), idPersona, nombreLimpio,
                opcional(contacto, MAX_NOMBRE), opcional(telefono, 30),
                opcional(correo, 120), opcional(direccion, 200));
    }

    public int crearSolicitud(UserSession session, Integer idProveedor, String solicitadoA,
                              String observaciones, boolean solicitado,
                              List<LineaSolicitudDraft> lineas)
            throws SQLException, ValidationException {
        UserSession s = sesionValida(session);
        exigirGestion(s, "crear solicitudes");
        int idPersona = exigirPersona(s);
        if (lineas == null || lineas.isEmpty()) {
            throw new ValidationException("Debe agregar al menos una linea a la solicitud.");
        }

        Set<String> materiales = new HashSet<>();
        for (int i = 0; i < lineas.size(); i++) {
            LineaSolicitudDraft linea = lineas.get(i);
            int n = i + 1;
            if (linea == null || linea.getIdMaterial() == null || linea.getIdMaterial().isBlank()) {
                throw new ValidationException("Linea " + n + ": el material es obligatorio.");
            }
            if (!materiales.add(linea.getIdMaterial().strip())) {
                throw new ValidationException("Linea " + n + ": el material esta repetido.");
            }
            if (linea.getCantidad() <= 0) {
                throw new ValidationException("Linea " + n + ": la cantidad debe ser mayor que cero.");
            }
        }

        String destinatario = opcional(solicitadoA, MAX_NOMBRE);
        if ((idProveedor == null) && (destinatario == null || destinatario.isBlank())) {
            throw new ValidationException("Indique un proveedor o el destinatario de la solicitud.");
        }

        return repository.crearSolicitud(
                s.getIdUser(), idPersona, idProveedor, destinatario,
                opcional(observaciones, MAX_TEXTO), solicitado,
                serializarLineasSolicitud(lineas));
    }

    public List<SolicitudCompraItem> listarSolicitudes(UserSession session)
            throws SQLException, ValidationException {
        UserSession s = sesionValida(session);
        if (s.isMasked()) {
            return List.of();
        }
        return repository.listarSolicitudes(s.getIdUser());
    }

    public List<DetalleSolicitudItem> listarDetalleSolicitud(UserSession session, int idSolicitud)
            throws SQLException, ValidationException {
        UserSession s = sesionValida(session);
        if (idSolicitud <= 0) {
            throw new ValidationException("Seleccione una solicitud valida.");
        }
        if (s.isMasked()) {
            return List.of();
        }
        return repository.listarDetalleSolicitud(s.getIdUser(), idSolicitud);
    }

    public int adjuntarDocumento(UserSession session, int idSolicitud, String tipoDocumento,
                                 File archivo)
            throws SQLException, IOException, ValidationException {
        UserSession s = sesionValida(session);
        exigirGestion(s, "adjuntar documentos");
        int idPersona = exigirPersona(s);
        if (idSolicitud <= 0) {
            throw new ValidationException("Seleccione una solicitud valida.");
        }
        if (tipoDocumento == null || !tipoDocumento.matches("OFICIO|REQUISICION")) {
            throw new ValidationException("Seleccione si el documento es OFICIO o REQUISICION.");
        }
        if (archivo == null || !archivo.isFile()) {
            throw new ValidationException("Seleccione una imagen JPG o PNG.");
        }
        if (archivo.length() <= 0 || archivo.length() > MAX_ARCHIVO_BYTES) {
            throw new ValidationException("La imagen debe pesar entre 1 byte y 2 MB.");
        }
        if (archivo.getName().length() > MAX_ARCHIVO_NOMBRE) {
            throw new ValidationException("El nombre del archivo supera 120 caracteres.");
        }

        String nombre = archivo.getName().toLowerCase(Locale.ROOT);
        String mime;
        if (nombre.endsWith(".jpg") || nombre.endsWith(".jpeg")) {
            mime = "image/jpeg";
        } else if (nombre.endsWith(".png")) {
            mime = "image/png";
        } else {
            throw new ValidationException("Solo se aceptan imagenes con extension .jpg, .jpeg o .png.");
        }

        byte[] contenido = Files.readAllBytes(archivo.toPath());
        if (contenido.length > MAX_ARCHIVO_BYTES) {
            throw new ValidationException("La imagen supera el limite de 2 MB.");
        }
        if (!coincideFirma(contenido, mime)) {
            throw new ValidationException("El contenido de la imagen no corresponde a su extension.");
        }

        return repository.adjuntarDocumento(
                s.getIdUser(), idPersona, idSolicitud, tipoDocumento,
                archivo.getName(), mime, contenido.length, sha256(contenido), contenido);
    }

    public List<DocumentoSolicitudItem> listarDocumentos(UserSession session, int idSolicitud)
            throws SQLException, ValidationException {
        UserSession s = sesionValida(session);
        exigirGestion(s, "ver documentos");
        if (idSolicitud <= 0) {
            throw new ValidationException("Seleccione una solicitud valida.");
        }
        if (s.isMasked()) {
            return List.of();
        }
        return repository.listarDocumentos(s.getIdUser(), idSolicitud);
    }

    public int registrarIngreso(UserSession session, int idSolicitud, String observaciones,
                                List<LineaIngresoDraft> lineas)
            throws SQLException, ValidationException {
        UserSession s = sesionValida(session);
        exigirOperacion(s, "registrar ingresos");
        int idPersona = exigirPersona(s);
        if (idSolicitud <= 0) {
            throw new ValidationException("Seleccione una solicitud valida.");
        }
        if (lineas == null || lineas.isEmpty()) {
            throw new ValidationException("Agregue al menos una linea al ingreso.");
        }

        Set<String> claves = new HashSet<>();
        for (int i = 0; i < lineas.size(); i++) {
            LineaIngresoDraft linea = lineas.get(i);
            int n = i + 1;
            if (linea == null || linea.getIdMaterial() == null || linea.getIdMaterial().isBlank()) {
                throw new ValidationException("Linea " + n + ": el material es obligatorio.");
            }
            if (linea.getCantidad() <= 0) {
                throw new ValidationException("Linea " + n + ": la cantidad debe ser mayor que cero.");
            }
            if (!estadoValido(linea.getEstadoMaterial())) {
                throw new ValidationException("Linea " + n + ": estado de material invalido.");
            }
            if (linea.isMaterialAdicional()) {
                if (linea.getIdDetalleSolicitud() != null) {
                    throw new ValidationException("Linea " + n + ": el material adicional no debe apuntar a una linea de solicitud.");
                }
            } else {
                if (linea.getIdDetalleSolicitud() == null) {
                    throw new ValidationException("Linea " + n + ": seleccione la linea de solicitud.");
                }
                if ("NO_ES_LO_SOLICITADO".equals(linea.getEstadoMaterial())) {
                    throw new ValidationException("Linea " + n + ": NO_ES_LO_SOLICITADO solo aplica a material adicional.");
                }
            }
            String clave = linea.getIdMaterial().strip() + "|" + linea.getEstadoMaterial();
            if (!claves.add(clave)) {
                throw new ValidationException("Linea " + n + ": material y estado repetidos.");
            }
        }

        return repository.registrarIngreso(
                s.getIdUser(), idPersona, idSolicitud,
                opcional(observaciones, MAX_TEXTO), serializarLineasIngreso(lineas));
    }

    public List<IngresoItem> listarIngresos(UserSession session)
            throws SQLException, ValidationException {
        UserSession s = sesionValida(session);
        if (s.isMasked()) {
            return List.of();
        }
        return repository.listarIngresos(s.getIdUser());
    }

    public List<DetalleIngresoItem> listarDetalleIngreso(UserSession session, int idIngreso)
            throws SQLException, ValidationException {
        UserSession s = sesionValida(session);
        if (idIngreso <= 0) {
            throw new ValidationException("Seleccione un ingreso valido.");
        }
        if (s.isMasked()) {
            return List.of();
        }
        return repository.listarDetalleIngreso(s.getIdUser(), idIngreso);
    }

    public int registrarDevolucion(UserSession session, int idDetalleIngreso,
                                   int cantidad, String motivo)
            throws SQLException, ValidationException {
        UserSession s = sesionValida(session);
        exigirOperacion(s, "registrar devoluciones");
        int idPersona = exigirPersona(s);
        if (idDetalleIngreso <= 0) {
            throw new ValidationException("Seleccione una linea de ingreso.");
        }
        if (cantidad <= 0) {
            throw new ValidationException("La cantidad a devolver debe ser mayor que cero.");
        }
        String motivoLimpio = obligatorio(motivo, "El motivo de la devolucion", MAX_TEXTO);
        return repository.registrarDevolucion(
                s.getIdUser(), idPersona, idDetalleIngreso, cantidad, motivoLimpio);
    }

    public List<DevolucionProveedorItem> listarDevoluciones(UserSession session)
            throws SQLException, ValidationException {
        UserSession s = sesionValida(session);
        if (s.isMasked()) {
            return List.of();
        }
        return repository.listarDevoluciones(s.getIdUser());
    }

    public List<BitacoraItem> listarBitacora(UserSession session, String modulo,
                                             LocalDate desde, LocalDate hasta)
            throws SQLException, ValidationException {
        UserSession s = sesionValida(session);
        exigirGestion(s, "ver la bitacora");
        validarRango(desde, hasta);
        if (s.isMasked()) {
            return List.of();
        }
        String filtro = modulo == null || modulo.isBlank() || "TODOS".equalsIgnoreCase(modulo)
                ? null : modulo.strip().toUpperCase(Locale.ROOT);
        return repository.listarBitacora(s.getIdUser(), filtro, desde, hasta);
    }

    public List<ExtravioItem> listarExtravios(UserSession session,
                                              LocalDate desde, LocalDate hasta)
            throws SQLException, ValidationException {
        UserSession s = sesionValida(session);
        validarRango(desde, hasta);
        if (s.isMasked()) {
            return List.of();
        }
        return repository.listarExtravios(s.getIdUser(), desde, hasta);
    }

    public static String serializarLineasSolicitud(List<LineaSolicitudDraft> lineas) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < lineas.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            LineaSolicitudDraft l = lineas.get(i);
            sb.append('{')
                    .append("\"id_material\":").append(jsonString(l.getIdMaterial())).append(',')
                    .append("\"cantidad\":").append(l.getCantidad()).append(',')
                    .append("\"marca\":").append(jsonString(l.getMarca()))
                    .append('}');
        }
        return sb.append(']').toString();
    }

    public static String serializarLineasIngreso(List<LineaIngresoDraft> lineas) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < lineas.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            LineaIngresoDraft l = lineas.get(i);
            sb.append('{')
                    .append("\"id_detalle_solicitud\":")
                    .append(l.getIdDetalleSolicitud() == null ? "null" : l.getIdDetalleSolicitud())
                    .append(',')
                    .append("\"id_material\":").append(jsonString(l.getIdMaterial())).append(',')
                    .append("\"cantidad\":").append(l.getCantidad()).append(',')
                    .append("\"estado_material\":").append(jsonString(l.getEstadoMaterial())).append(',')
                    .append("\"observaciones\":").append(jsonString(l.getObservaciones())).append(',')
                    .append("\"material_adicional\":").append(l.isMaterialAdicional() ? 1 : 0)
                    .append('}');
        }
        return sb.append(']').toString();
    }

    private static boolean estadoValido(String estado) {
        return "BUEN_ESTADO".equals(estado)
                || "MAL_ESTADO".equals(estado)
                || "NO_ES_LO_SOLICITADO".equals(estado);
    }

    private static boolean coincideFirma(byte[] contenido, String mime) {
        if ("image/png".equals(mime)) {
            return contenido.length >= 8
                    && (contenido[0] & 0xFF) == 0x89
                    && contenido[1] == 0x50 && contenido[2] == 0x4E && contenido[3] == 0x47
                    && contenido[4] == 0x0D && contenido[5] == 0x0A
                    && contenido[6] == 0x1A && contenido[7] == 0x0A;
        }
        return contenido.length >= 2
                && (contenido[0] & 0xFF) == 0xFF
                && (contenido[1] & 0xFF) == 0xD8;
    }

    private static String sha256(byte[] contenido) throws ValidationException {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenido));
        } catch (NoSuchAlgorithmException e) {
            throw new ValidationException("No se pudo calcular el SHA-256 del archivo.");
        }
    }

    private static void validarRango(LocalDate desde, LocalDate hasta) throws ValidationException {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ValidationException("La fecha inicial no puede ser posterior a la final.");
        }
    }

    private static UserSession sesionValida(UserSession session) throws ValidationException {
        if (session == null) {
            throw new ValidationException("No hay una sesion activa.");
        }
        return session;
    }

    private static int exigirPersona(UserSession session) throws ValidationException {
        if (session.getPersonId() == null) {
            throw new ValidationException("La cuenta activa no tiene una persona asociada.");
        }
        return session.getPersonId();
    }

    private static void exigirGestion(UserSession session, String accion) throws ValidationException {
        Role rol = session.getRole();
        if (rol != Role.MANAGER && rol != Role.DEVELOPER) {
            throw new ValidationException("Solo ENCARGADO o DESARROLLADOR puede " + accion + ".");
        }
    }

    private static void exigirOperacion(UserSession session, String accion) throws ValidationException {
        Role rol = session.getRole();
        if (rol != Role.OPERATOR && rol != Role.MANAGER && rol != Role.DEVELOPER) {
            throw new ValidationException("No tiene permiso para " + accion + ".");
        }
    }

    private static String obligatorio(String valor, String campo, int max) throws ValidationException {
        String limpio = valor == null ? "" : valor.strip();
        if (limpio.isEmpty()) {
            throw new ValidationException(campo + " es obligatorio.");
        }
        if (limpio.length() > max) {
            throw new ValidationException(campo + " supera " + max + " caracteres.");
        }
        return limpio;
    }

    private static String opcional(String valor, int max) throws ValidationException {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String limpio = valor.strip();
        if (limpio.length() > max) {
            throw new ValidationException("Un texto supera " + max + " caracteres.");
        }
        return limpio;
    }

    private static String jsonString(String valor) {
        if (valor == null || valor.isBlank()) {
            return "null";
        }
        String limpio = valor.strip();
        StringBuilder out = new StringBuilder(limpio.length() + 4);
        out.append('"');
        for (int i = 0; i < limpio.length(); i++) {
            char c = limpio.charAt(i);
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
        return out.append('"').toString();
    }

    /** Error de validacion de negocio, separado de SQLException. */
    public static class ValidationException extends Exception {
        public ValidationException(String message) {
            super(message);
        }
    }
}
