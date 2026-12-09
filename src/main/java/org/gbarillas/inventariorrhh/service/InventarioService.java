package org.gbarillas.inventariorrhh.service;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.ConstanciaCarnetItem;
import org.gbarillas.inventariorrhh.model.InventarioMensualItem;
import org.gbarillas.inventariorrhh.model.MaterialItem;
import org.gbarillas.inventariorrhh.model.NotificacionItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.repository.InventarioRepository;

/**
 * Servicio de lógica de negocio para el módulo de Inventario:
 * - Consulta de balance mensual de kardex
 * - Alta de nuevos materiales y stock inicial
 * - Reporte de mermas
 * - Constancia mensual de entrega de carnets
 */
public class InventarioService {

    private final InventarioRepository inventarioRepository;

    public InventarioService(Db db) {
        this.inventarioRepository = new InventarioRepository(db);
    }

    /**
     * Obtiene el balance mensual de materiales para el mes indicado.
     */
    public List<InventarioMensualItem> listarInventarioMensual(LocalDate mes) throws SQLException {
        if (mes == null) {
            mes = LocalDate.now();
        }
        return inventarioRepository.listarInventarioMensual(mes);
    }

    /**
     * Variante para la sesion activa: en modo de prueba no consulta ni muestra
     * el kardex real.
     */
    public List<InventarioMensualItem> listarInventarioMensual(LocalDate mes, UserSession session)
            throws SQLException {
        if (session != null && session.isMasked()) {
            return List.of();
        }
        return listarInventarioMensual(mes);
    }

    /**
     * Valida y registra un nuevo material en el catálogo con su saldo inicial.
     * Solo permitido para roles ENCARGADO o DESARROLLADOR.
     */
    public void crearMaterialInicial(
            UserSession session,
            String idMaterial,
            String nombreMaterial,
            int cantidadInicial,
            boolean esCarnet,
            BigDecimal precioMaterial,
            String motivo
    ) throws ValidationException, SQLException {

        if (session == null || session.getPersonId() == null) {
            throw new ValidationException("No hay una sesión activa válida con persona asociada.");
        }

        if (session.getRole() != Role.MANAGER && session.getRole() != Role.DEVELOPER) {
            throw new ValidationException("Acceso denegado: Solo el ENCARGADO o DESARROLLADOR puede dar de alta materiales.");
        }

        if (idMaterial == null || !idMaterial.strip().matches("^[A-Za-z0-9-]+$")) {
            throw new ValidationException("El código del material solo puede contener letras, números y guiones (ej. MAT-001, PAPEL-BOND).");
        }

        if (idMaterial.strip().length() > 30) {
            throw new ValidationException("El código del material no puede superar los 30 caracteres.");
        }

        if (nombreMaterial == null || nombreMaterial.isBlank()) {
            throw new ValidationException("El nombre del material es obligatorio.");
        }

        if (nombreMaterial.strip().length() > 100) {
            throw new ValidationException("El nombre del material no puede superar los 100 caracteres.");
        }

        if (cantidadInicial < 0) {
            throw new ValidationException("La cantidad inicial no puede ser negativa.");
        }

        if (precioMaterial != null && precioMaterial.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El precio del material no puede ser negativo.");
        }

        if (motivo == null || motivo.isBlank()) {
            throw new ValidationException("Debe ingresar un motivo o justificación para el alta del material (se registrará en el kardex).");
        }

        inventarioRepository.crearMaterialInicial(
                session.getIdUser(),
                session.getPersonId(),
                idMaterial.strip().toUpperCase(),
                nombreMaterial.strip(),
                cantidadInicial,
                esCarnet,
                precioMaterial,
                motivo.strip()
        );
    }

    /**
     * Registra una merma de material o carnet arruinado.
     */
    public int registrarMerma(
            UserSession session,
            String idMaterial,
            int cantidad,
            String codigoCarnet,
            String motivo,
            boolean esCarnet
    ) throws ValidationException, SQLException {

        if (session == null || session.getPersonId() == null) {
            throw new ValidationException("No hay una sesión activa válida con persona asociada.");
        }

        if (idMaterial == null || idMaterial.isBlank()) {
            throw new ValidationException("Seleccione un material para reportar la merma.");
        }

        if (cantidad <= 0) {
            throw new ValidationException("La cantidad de merma debe ser mayor a 0.");
        }

        if (esCarnet) {
            if (cantidad != 1) {
                throw new ValidationException("Cada merma de carné debe ser exactamente de 1 unidad.");
            }
            if (codigoCarnet == null || codigoCarnet.isBlank()) {
                throw new ValidationException("Para reportar merma de carné es obligatorio ingresar el código impreso de la tarjeta dañada.");
            }
        }

        if (motivo == null || motivo.isBlank()) {
            throw new ValidationException("Debe ingresar el motivo de la merma (ej. Error de impresión, material defectuoso, tarjeta atascada).");
        }

        return inventarioRepository.registrarMerma(
                session.getIdUser(),
                session.getPersonId(),
                idMaterial.strip(),
                cantidad,
                (codigoCarnet != null && !codigoCarnet.isBlank()) ? codigoCarnet.strip() : null,
                motivo.strip()
        );
    }

    /**
     * Consulta la constancia mensual de entrega de carnets por renglón.
     */
    public List<ConstanciaCarnetItem> listarConstanciaCarnets(LocalDate mes, String renglon) throws ValidationException, SQLException {
        if (mes == null) {
            mes = LocalDate.now();
        }

        if (renglon == null || !renglon.strip().matches("^[0-9]{3}$")) {
            throw new ValidationException("El renglón debe tener 3 dígitos (ej. 011, 022, 029, 031).");
        }

        return inventarioRepository.listarConstanciaCarnets(mes, renglon.strip());
    }

    /**
     * Variante para la sesion activa: en modo de prueba no consulta ni muestra
     * la constancia real de carnets.
     */
    public List<ConstanciaCarnetItem> listarConstanciaCarnets(LocalDate mes, String renglon,
                                                              UserSession session)
            throws ValidationException, SQLException {
        if (session != null && session.isMasked()) {
            if (renglon == null || !renglon.strip().matches("^[0-9]{3}$")) {
                throw new ValidationException("El renglón debe tener 3 dígitos (ej. 011, 022, 029, 031).");
            }
            return List.of();
        }
        return listarConstanciaCarnets(mes, renglon);
    }

    /**
     * Obtiene el catálogo completo de materiales.
     */
    public List<MaterialItem> listarCatalogoCompleto() throws SQLException {
        return inventarioRepository.listarCatalogoCompleto();
    }

    public List<MaterialItem> listarCatalogoCompleto(UserSession session) throws SQLException {
        if (session != null && session.isMasked()) {
            // El modo de prueba no muestra el catalogo real ni sus precios/stock.
            return List.of();
        }
        return inventarioRepository.listarCatalogoCompleto();
    }

    /**
     * Reabastece o ajusta el stock de un material o carnet existente en el inventario.
     * Genera un movimiento formal de AJUSTE en el Kardex.
     */
    public void ajustarStockMaterial(
            UserSession session,
            String idMaterial,
            int cantidadAjuste,
            String motivo
    ) throws ValidationException, SQLException {

        if (session == null || session.getPersonId() == null) {
            throw new ValidationException("No hay una sesión activa válida con persona asociada.");
        }

        if (session.getRole() != Role.MANAGER && session.getRole() != Role.DEVELOPER) {
            throw new ValidationException("Acceso denegado: Solo el ENCARGADO o DESARROLLADOR puede ajustar el stock.");
        }

        if (idMaterial == null || idMaterial.isBlank()) {
            throw new ValidationException("Debe seleccionar un material para ajustar.");
        }

        if (cantidadAjuste == 0) {
            throw new ValidationException("La cantidad de ajuste no puede ser cero.");
        }

        if (motivo == null || motivo.isBlank()) {
            throw new ValidationException("Debe ingresar el motivo de la entrada o ajuste de stock.");
        }

        inventarioRepository.ajustarStockMaterial(
                session.getIdUser(),
                session.getPersonId(),
                idMaterial.strip(),
                cantidadAjuste,
                motivo.strip()
        );
    }

    /**
     * Desactiva (elimina lógicamente) o reactiva un material en el catálogo.
     */
    public void cambiarEstadoMaterial(
            UserSession session,
            String idMaterial,
            boolean nuevoEstado
    ) throws ValidationException, SQLException {

        if (session == null) {
            throw new ValidationException("No hay una sesión activa.");
        }

        if (session.getPersonId() == null) {
            throw new ValidationException("La cuenta no tiene una persona asociada. No se puede auditar el cambio de estado.");
        }

        if (session.getRole() != Role.MANAGER && session.getRole() != Role.DEVELOPER) {
            throw new ValidationException("Acceso denegado: Solo el ENCARGADO o DESARROLLADOR puede modificar el estado de materiales.");
        }

        if (idMaterial == null || idMaterial.isBlank()) {
            throw new ValidationException("Debe especificar el código de material.");
        }

        inventarioRepository.cambiarEstadoMaterial(
                session.getIdUser(),
                idMaterial.strip(),
                nuevoEstado
        );
    }

    /**
     * Solicita la eliminación de un material. Solo permitido para ENCARGADO o
     * DESARROLLADOR. No borra el material ni su historial: crea notificaciones
     * auditadas para ambos roles con el desglose de movimientos.
     */
    public void eliminarMaterial(
            UserSession session,
            String idMaterial
    ) throws ValidationException, SQLException {

        validarSesionEliminacionMaterial(session, idMaterial);

        inventarioRepository.eliminarMaterial(
                session.getIdUser(),
                session.getPersonId(),
                idMaterial.strip()
        );
    }

    /**
     * Confirma la eliminación definitiva del historial y del material.
     * Solo permitido para ENCARGADO o DESARROLLADOR.
     */
    public void eliminarHistorialMaterial(
            UserSession session,
            String idMaterial
    ) throws ValidationException, SQLException {

        validarSesionEliminacionMaterial(session, idMaterial);

        inventarioRepository.eliminarHistorialMaterial(
                session.getIdUser(),
                session.getPersonId(),
                idMaterial.strip()
        );
    }

    private void validarSesionEliminacionMaterial(UserSession session, String idMaterial)
            throws ValidationException {
        if (session == null) {
            throw new ValidationException("No hay una sesión activa.");
        }

        if (session.getPersonId() == null) {
            throw new ValidationException("La cuenta no tiene una persona asociada. No se puede auditar la eliminación del material.");
        }

        if (session.getRole() != Role.MANAGER && session.getRole() != Role.DEVELOPER) {
            throw new ValidationException("Acceso denegado: Solo el ENCARGADO o DESARROLLADOR puede eliminar materiales.");
        }

        if (idMaterial == null || idMaterial.isBlank()) {
            throw new ValidationException("Debe seleccionar un material para eliminar.");
        }
    }

    /**
     * Lista las notificaciones vigentes del rol del usuario autenticado.
     */
    public List<NotificacionItem> listarNotificaciones(UserSession session)
            throws ValidationException, SQLException {
        validarSesionNotificaciones(session);
        if (session.isMasked()) {
            return List.of();
        }
        return inventarioRepository.listarNotificaciones(session.getIdUser());
    }

    /**
     * Marca como leída una notificación del rol del usuario autenticado.
     */
    public void marcarNotificacionLeida(UserSession session, int idNotificacion)
            throws ValidationException, SQLException {
        validarSesionNotificaciones(session);
        if (idNotificacion <= 0) {
            throw new ValidationException("La notificación seleccionada no es válida.");
        }
        inventarioRepository.marcarNotificacionLeida(session.getIdUser(), idNotificacion);
    }

    /**
     * Oculta del panel una notificación revisada, conservando la auditoría.
     */
    public void eliminarNotificacion(UserSession session, int idNotificacion)
            throws ValidationException, SQLException {
        validarSesionNotificaciones(session);
        if (idNotificacion <= 0) {
            throw new ValidationException("La notificación seleccionada no es válida.");
        }
        inventarioRepository.eliminarNotificacion(session.getIdUser(), idNotificacion);
    }

    private void validarSesionNotificaciones(UserSession session) throws ValidationException {
        if (session == null) {
            throw new ValidationException("No hay una sesión activa.");
        }

        if (session.getIdUser() <= 0) {
            throw new ValidationException("La sesión no tiene un usuario válido.");
        }

        if (session.getRole() != Role.MANAGER && session.getRole() != Role.DEVELOPER) {
            throw new ValidationException("Acceso denegado: Solo el ENCARGADO o DESARROLLADOR puede gestionar las notificaciones.");
        }
    }

    public static class ValidationException extends Exception {
        public ValidationException(String message) {
            super(message);
        }
    }
}
