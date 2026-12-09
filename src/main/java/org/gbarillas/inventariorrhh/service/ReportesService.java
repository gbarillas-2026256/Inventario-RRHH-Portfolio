package org.gbarillas.inventariorrhh.service;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.HistorialEstadoItem;
import org.gbarillas.inventariorrhh.model.ReporteDetalladoItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.repository.ReportesRepository;

/**
 * Servicio de lógica de negocio para la gestión formal de reportes de auditoría e incidencias.
 * Flujo de estados: PENDIENTE -> OBSERVADO -> PENDIENTE (corregido) -> APROBADO (cerrado definitivo).
 */
public class ReportesService {

    private final ReportesRepository reportesRepository;

    public ReportesService(Db db) {
        this.reportesRepository = new ReportesRepository(Objects.requireNonNull(db, "La base de datos no puede ser nula"));
    }

    /**
     * Consulta reportes aplicando filtros opcionales de estado, tipo y búsqueda textual.
     */
    public List<ReporteDetalladoItem> listarReportes(String estadoFiltro, String tipoFiltro, String busqueda) throws SQLException {
        return reportesRepository.listarReportes(estadoFiltro, tipoFiltro, busqueda);
    }

    /**
     * Variante para la sesion activa: en modo de prueba no se listan reportes
     * reales.
     */
    public List<ReporteDetalladoItem> listarReportes(String estadoFiltro, String tipoFiltro, String busqueda,
                                                     UserSession session) throws SQLException {
        if (session != null && session.isMasked()) {
            return List.of();
        }
        return listarReportes(estadoFiltro, tipoFiltro, busqueda);
    }

    /**
     * Consulta el historial completo de auditoría y comentarios de un reporte.
     */
    public List<HistorialEstadoItem> listarHistorialReporte(int idReporte) throws SQLException {
        return reportesRepository.listarHistorialReporte(idReporte);
    }

    /**
     * Variante para la sesion activa: en modo de prueba el historial queda
     * vacio.
     */
    public List<HistorialEstadoItem> listarHistorialReporte(int idReporte, UserSession session)
            throws SQLException {
        if (session != null && session.isMasked()) {
            return List.of();
        }
        return listarHistorialReporte(idReporte);
    }

    /**
     * Crea un nuevo reporte en estado PENDIENTE.
     */
    public int crearReporte(
            UserSession session,
            String tipoReporte,
            String titulo,
            String descripcion,
            LocalDate periodoInicio,
            LocalDate periodoFin
    ) throws ValidationException, SQLException {

        if (session == null) {
            throw new ValidationException("No hay una sesión activa de usuario.");
        }

        if (tipoReporte == null || tipoReporte.isBlank()) {
            throw new ValidationException("Debe seleccionar un tipo de reporte.");
        }

        tipoReporte = tipoReporte.strip().toUpperCase();
        if (!List.of("DIARIO", "MENSUAL", "FALLA", "FALTA", "OTRO").contains(tipoReporte)) {
            throw new ValidationException("Tipo de reporte no válido: " + tipoReporte);
        }

        if (titulo == null || titulo.isBlank()) {
            throw new ValidationException("El título del reporte es obligatorio.");
        }

        if (titulo.strip().length() > 120) {
            throw new ValidationException("El título no puede exceder los 120 caracteres.");
        }

        if (tipoReporte.equals("DIARIO") || tipoReporte.equals("MENSUAL")) {
            if (periodoInicio == null || periodoFin == null) {
                throw new ValidationException("Los reportes periódicos (DIARIO y MENSUAL) exigen fechas de inicio y fin.");
            }
            if (tipoReporte.equals("DIARIO") && !periodoInicio.equals(periodoFin)) {
                throw new ValidationException("Un reporte DIARIO debe tener la misma fecha de inicio y fin.");
            }
        }

        if (periodoInicio != null && periodoFin != null && periodoFin.isBefore(periodoInicio)) {
            throw new ValidationException("La fecha de fin no puede ser anterior a la de inicio.");
        }

        return reportesRepository.crearReporte(
                session.getIdUser(),
                tipoReporte,
                titulo.strip(),
                descripcion != null ? descripcion.strip() : null,
                periodoInicio,
                periodoFin
        );
    }

    /**
     * Aprueba un reporte en estado PENDIENTE cerrándolo definitivamente.
     * Restringido a usuarios con rol ENCARGADO o DESARROLLADOR.
     */
    public void aprobarReporte(UserSession session, int idReporte, String comentario)
            throws ValidationException, SecurityException, SQLException {

        validarPermisoAprobacion(session);

        if (idReporte <= 0) {
            throw new ValidationException("Identificador de reporte no válido.");
        }

        reportesRepository.cambiarEstadoReporte(
                session.getIdUser(),
                idReporte,
                "APROBADO",
                (comentario != null && !comentario.isBlank()) ? comentario.strip() : "Reporte aprobado y verificado conforme."
        );
    }

    /**
     * Observa un reporte en estado PENDIENTE solicitando correcciones o justificación.
     * Restringido a usuarios con rol ENCARGADO o DESARROLLADOR.
     */
    public void observarReporte(UserSession session, int idReporte, String comentario)
            throws ValidationException, SecurityException, SQLException {

        validarPermisoAprobacion(session);

        if (idReporte <= 0) {
            throw new ValidationException("Identificador de reporte no válido.");
        }

        if (comentario == null || comentario.isBlank()) {
            throw new ValidationException("Para marcar un reporte como OBSERVADO es obligatorio indicar el motivo u observación.");
        }

        reportesRepository.cambiarEstadoReporte(
                session.getIdUser(),
                idReporte,
                "OBSERVADO",
                comentario.strip()
        );
    }

    /**
     * Reabre un reporte en estado OBSERVADO tras haber realizado las aclaraciones o correcciones,
     * regresándolo a estado PENDIENTE para una nueva revisión.
     */
    public void reabrirReporte(UserSession session, int idReporte, String comentario)
            throws ValidationException, SQLException {

        if (session == null) {
            throw new ValidationException("No hay una sesión activa de usuario.");
        }

        if (idReporte <= 0) {
            throw new ValidationException("Identificador de reporte no válido.");
        }

        if (comentario == null || comentario.isBlank()) {
            throw new ValidationException("Debe ingresar un comentario describiendo la corrección o justificación efectuada.");
        }

        reportesRepository.reabrirReporteObservado(
                session.getIdUser(),
                idReporte,
                comentario.strip()
        );
    }

    private void validarPermisoAprobacion(UserSession session) {
        if (session == null) {
            throw new SecurityException("No hay una sesión activa de usuario.");
        }
        Role rol = session.getRole();
        if (rol != Role.MANAGER && rol != Role.DEVELOPER) {
            throw new SecurityException("Solo el Encargado o Desarrollador puede aprobar u observar reportes.");
        }
    }

    /**
     * Estadísticas rápidas para las tarjetas KPI de la pantalla.
     */
    public ResumenReportes calcularResumen(List<ReporteDetalladoItem> items) {
        if (items == null || items.isEmpty()) {
            return new ResumenReportes(0, 0, 0, 0);
        }
        int pendientes = 0;
        int observados = 0;
        int aprobados = 0;

        for (ReporteDetalladoItem item : items) {
            if ("PENDIENTE".equalsIgnoreCase(item.getEstado())) {
                pendientes++;
            } else if ("OBSERVADO".equalsIgnoreCase(item.getEstado())) {
                observados++;
            } else if ("APROBADO".equalsIgnoreCase(item.getEstado())) {
                aprobados++;
            }
        }
        return new ResumenReportes(items.size(), pendientes, observados, aprobados);
    }

    public static class ValidationException extends Exception {
        public ValidationException(String message) {
            super(message);
        }
    }

    public record ResumenReportes(int total, int pendientes, int observados, int aprobados) {}
}
