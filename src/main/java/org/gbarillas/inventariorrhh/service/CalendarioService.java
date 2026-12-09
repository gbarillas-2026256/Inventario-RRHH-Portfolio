package org.gbarillas.inventariorrhh.service;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.gbarillas.inventariorrhh.model.EventoCalendarioItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.SolicitudAusenciaItem;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.repository.CalendarioRepository;

/**
 * Logica de negocio para Calendario Institucional, Ausencias y Vacaciones.
 *
 * Las validaciones de negocio que no dependen de MySQL se hacen aqui.
 * Las restricciones de integridad (solapamiento, permisos, etc.) tambien
 * se validan en los procedimientos almacenados (defensa en profundidad).
 */
public class CalendarioService {

    private final CalendarioRepository repo;

    public CalendarioService(CalendarioRepository repo) {
        this.repo = repo;
    }

    // ------------------------- EVENTOS -------------------------

    public int crearEvento(UserSession sesion, String titulo, String descripcion,
                           LocalDate fechaInicio, LocalDate fechaFin,
                           String tipoEvento, String aplicaA) throws SQLException {
        validarAdmin(sesion);
        validarTextoObligatorio(titulo, "El titulo del evento es obligatorio.");
        validarFechas(fechaInicio, fechaFin);
        return repo.crearEvento(titulo.strip(), descripcion, fechaInicio, fechaFin,
                tipoEvento, aplicaA, sesion.getIdUser());
    }

    public void actualizarEvento(UserSession sesion, int idEvento, String titulo,
                                  String descripcion, LocalDate fechaInicio,
                                  LocalDate fechaFin, String tipoEvento,
                                  String aplicaA, boolean activo) throws SQLException {
        validarAdmin(sesion);
        validarTextoObligatorio(titulo, "El titulo del evento es obligatorio.");
        validarFechas(fechaInicio, fechaFin);
        repo.actualizarEvento(idEvento, titulo.strip(), descripcion,
                fechaInicio, fechaFin, tipoEvento, aplicaA, activo, sesion.getIdUser());
    }

    public void eliminarEvento(UserSession sesion, int idEvento) throws SQLException {
        validarAdmin(sesion);
        repo.eliminarEvento(idEvento, sesion.getIdUser());
    }

    public List<EventoCalendarioItem> listarEventos(int mes, int anio) throws SQLException {
        return repo.listarEventos(mes, anio);
    }

    /**
     * Variante para la sesion activa: en modo de prueba no muestra los eventos
     * reales del calendario.
     */
    public List<EventoCalendarioItem> listarEventos(int mes, int anio, UserSession sesion)
            throws SQLException {
        if (sesion != null && sesion.isMasked()) {
            return List.of();
        }
        return listarEventos(mes, anio);
    }

    /**
     * Siembra los feriados nacionales y asuetos del Congreso para el año indicado.
     *
     * <p>Es idempotente: omite los eventos cuyo tipo ya cubre la fecha de inicio
     * del predeterminado. Cuando {@code forzar} es {@code false} y ya existe el
     * feriado de Año Nuevo, se asume que el año ya fue sembrado y no se consultan
     * los doce meses. El botón de administración usa {@code forzar = true} para
     * reparar años con eventos faltantes.</p>
     *
     * @return cantidad de eventos creados
     */
    public int sembrarPredeterminados(UserSession sesion, int anio, boolean forzar) throws SQLException {
        validarAdmin(sesion);
        if (sesion.isMasked()) {
            return 0;
        }

        if (!forzar) {
            boolean anioSembrado = repo.listarEventos(1, anio).stream()
                    .anyMatch(e -> FeriadosGuatemala.TIPO_FERIADO_NACIONAL.equals(e.getTipoEvento())
                            && e.getFechaInicio() != null
                            && e.getFechaInicio().getMonthValue() == 1
                            && e.getFechaInicio().getDayOfMonth() == 1);
            if (anioSembrado) {
                return 0;
            }
        }

        List<EventoCalendarioItem> existentes = new ArrayList<>();
        for (int mes = 1; mes <= 12; mes++) {
            existentes.addAll(repo.listarEventos(mes, anio));
        }

        int creados = 0;
        for (FeriadosGuatemala.EventoPredeterminado predeterminado
                : FeriadosGuatemala.paraAnio(anio)) {
            boolean yaExiste = existentes.stream().anyMatch(e ->
                    predeterminado.tipoEvento().equals(e.getTipoEvento())
                            && e.getFechaInicio() != null
                            && e.getFechaFin() != null
                            && !predeterminado.inicio().isBefore(e.getFechaInicio())
                            && !predeterminado.inicio().isAfter(e.getFechaFin()));
            if (yaExiste) {
                continue;
            }

            int idEvento = repo.crearEvento(
                    predeterminado.titulo(),
                    predeterminado.descripcion(),
                    predeterminado.inicio(),
                    predeterminado.fin(),
                    predeterminado.tipoEvento(),
                    predeterminado.aplicaA(),
                    sesion.getIdUser());
            creados++;
            existentes.add(new EventoCalendarioItem(
                    idEvento,
                    predeterminado.titulo(),
                    predeterminado.descripcion(),
                    predeterminado.inicio(),
                    predeterminado.fin(),
                    predeterminado.tipoEvento(),
                    predeterminado.aplicaA(),
                    true,
                    sesion.getUsername(),
                    null,
                    null));
        }
        return creados;
    }

    // --------------------- SOLICITUDES -------------------------

    public int solicitarAusencia(UserSession sesion, int idPersona,
                                  String tipoSolicitud, LocalDate fechaInicio,
                                  LocalDate fechaFin, String motivo,
                                  String documentoRef) throws SQLException {
        if (sesion == null) {
            throw new IllegalArgumentException("No hay una sesion activa.");
        }
        if (sesion.getRole() == Role.OPERATOR) {
            if (sesion.getPersonId() == null) {
                throw new IllegalArgumentException("La cuenta no tiene una persona asociada.");
            }
            idPersona = sesion.getPersonId();
            if ("SUSPENSION".equals(tipoSolicitud)) {
                throw new IllegalArgumentException("La operacion no puede registrar suspensiones.");
            }
        }
        validarFechas(fechaInicio, fechaFin);
        return repo.solicitarAusencia(idPersona, tipoSolicitud,
                fechaInicio, fechaFin, motivo, documentoRef, sesion.getIdUser());
    }

    public void aprobarSolicitud(UserSession sesion, int idSolicitud,
                                  String observaciones) throws SQLException {
        validarAdmin(sesion);
        repo.resolverSolicitud(idSolicitud, "APROBADA", sesion.getIdUser(), observaciones);
    }

    public void rechazarSolicitud(UserSession sesion, int idSolicitud,
                                   String observaciones) throws SQLException {
        validarAdmin(sesion);
        repo.resolverSolicitud(idSolicitud, "RECHAZADA", sesion.getIdUser(), observaciones);
    }

    public void cancelarSolicitud(UserSession sesion, int idSolicitud,
                                   String observaciones) throws SQLException {
        if (sesion == null) {
            throw new IllegalArgumentException("No hay una sesion activa.");
        }
        repo.cancelarSolicitud(idSolicitud, sesion.getIdUser(), observaciones);
    }

    public List<SolicitudAusenciaItem> listarSolicitudes(UserSession sesion, Integer idPersona,
                                                          String estado, Integer mes,
                                                          Integer anio) throws SQLException {
        if (sesion == null) {
            throw new IllegalArgumentException("No hay una sesion activa.");
        }
        if (sesion.isMasked()) {
            return List.of();
        }
        if (sesion.getRole() == Role.OPERATOR) {
            if (sesion.getPersonId() == null) {
                throw new IllegalArgumentException("La cuenta no tiene una persona asociada.");
            }
            idPersona = sesion.getPersonId();
        }
        return repo.listarSolicitudes(sesion.getIdUser(), idPersona, estado, mes, anio);
    }

    public List<SolicitudAusenciaItem> listarAusenciasMes(int mes, int anio) throws SQLException {
        return repo.listarAusenciasMes(mes, anio);
    }

    /**
     * Variante para la sesion activa: en modo de prueba no muestra las
     * ausencias reales del calendario.
     */
    public List<SolicitudAusenciaItem> listarAusenciasMes(int mes, int anio, UserSession sesion)
            throws SQLException {
        if (sesion != null && sesion.isMasked()) {
            return List.of();
        }
        return listarAusenciasMes(mes, anio);
    }

    public int contarDiasHabiles(LocalDate fechaInicio, LocalDate fechaFin) throws SQLException {
        return repo.contarDiasHabiles(fechaInicio, fechaFin);
    }

    // --------------------- VALIDACIONES ------------------------

    private void validarAdmin(UserSession sesion) {
        if (sesion == null) {
            throw new IllegalArgumentException("No hay una sesion activa.");
        }
        if (sesion.getRole() != Role.MANAGER && sesion.getRole() != Role.DEVELOPER) {
            throw new IllegalArgumentException("Solo el ENCARGADO o DESARROLLADOR puede realizar esta accion.");
        }
    }

    private void validarTextoObligatorio(String texto, String mensaje) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException(mensaje);
        }
    }

    private void validarFechas(LocalDate inicio, LocalDate fin) {
        if (inicio == null || fin == null) {
            throw new IllegalArgumentException("Las fechas de inicio y fin son obligatorias.");
        }
        if (fin.isBefore(inicio)) {
            throw new IllegalArgumentException("La fecha de fin no puede ser anterior a la de inicio.");
        }
    }
}
