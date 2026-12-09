package org.gbarillas.inventariorrhh.service;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.BienItem;
import org.gbarillas.inventariorrhh.model.HistorialVerificacionItem;
import org.gbarillas.inventariorrhh.model.ReporteItem;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.repository.BienesRepository;

/**
 * Servicio de lógica de negocio para la verificación y auditoría de bienes patrimoniales.
 */
public class BienesService {

    private final BienesRepository bienesRepository;

    public BienesService(Db db) {
        this.bienesRepository = new BienesRepository(db);
    }

    public List<BienItem> listarBienes() throws SQLException {
        return bienesRepository.listarBienes();
    }

    public List<BienItem> listarBienes(UserSession session) throws SQLException {
        if (session != null && session.isMasked()) {
            // El modo de prueba no muestra el resguardo real: la pantalla queda vacia.
            return List.of();
        }
        return bienesRepository.listarBienes();
    }

    public int registrarVerificacion(
            UserSession session,
            String noBien,
            String verificacion,
            String estadoFisico,
            String observaciones,
            Integer idReporteExistente
    ) throws ValidationException, SQLException {

        if (session == null || session.getPersonId() == null) {
            throw new ValidationException("No hay una sesión activa válida con persona asociada.");
        }

        if (noBien == null || noBien.isBlank()) {
            throw new ValidationException("Debe seleccionar un bien para verificar.");
        }

        if (verificacion == null || (!verificacion.equals("ENCONTRADO") && !verificacion.equals("FALTANTE"))) {
            throw new ValidationException("El resultado de la verificación debe ser ENCONTRADO o FALTANTE.");
        }

        if (verificacion.equals("ENCONTRADO")) {
            if (estadoFisico == null || estadoFisico.isBlank()) {
                throw new ValidationException("Para un bien ENCONTRADO debe seleccionar el estado físico (Buen Estado, En Caja, Regular o Mal Estado).");
            }
        } else {
            // FALTANTE
            estadoFisico = null;
        }

        return bienesRepository.verificarBien(
                session.getIdUser(),
                session.getPersonId(),
                noBien.strip(),
                verificacion,
                estadoFisico,
                observaciones,
                idReporteExistente
        );
    }

    public List<HistorialVerificacionItem> listarHistorialBien(String noBien) throws SQLException {
        if (noBien == null || noBien.isBlank()) {
            return List.of();
        }
        return bienesRepository.listarHistorialBien(noBien.strip());
    }

    public List<HistorialVerificacionItem> listarHistorialBien(String noBien, UserSession session)
            throws SQLException {
        if (session != null && session.isMasked()) {
            return List.of();
        }
        return listarHistorialBien(noBien);
    }

    public List<ReporteItem> listarReportesFaltaActivos() throws SQLException {
        return bienesRepository.listarReportesFaltaActivos();
    }

    public List<ReporteItem> listarReportesFaltaActivos(UserSession session) throws SQLException {
        if (session != null && session.isMasked()) {
            return List.of();
        }
        return listarReportesFaltaActivos();
    }

    public static class ResumenBienes {
        public final int total;
        public final int encontrados;
        public final int faltantes;
        public final int pendientes;
        public final BigDecimal valorTotal;

        public ResumenBienes(int total, int encontrados, int faltantes, int pendientes, BigDecimal valorTotal) {
            this.total = total;
            this.encontrados = encontrados;
            this.faltantes = faltantes;
            this.pendientes = pendientes;
            this.valorTotal = valorTotal;
        }
    }

    public ResumenBienes calcularResumen(List<BienItem> bienes) {
        return calcularResumen(bienes, null);
    }

    public ResumenBienes calcularResumen(List<BienItem> bienes, UserSession session) {
        int encontrados = 0;
        int faltantes = 0;
        int pendientes = 0;
        BigDecimal valorTotal = BigDecimal.ZERO;

        for (BienItem b : bienes) {
            if (b.getValor() != null) {
                valorTotal = valorTotal.add(b.getValor());
            }

            switch (b.getVerificacion()) {
                case "ENCONTRADO" -> encontrados++;
                case "FALTANTE" -> faltantes++;
                default -> pendientes++;
            }
        }

        boolean enmascarado = session != null && session.isMasked();
        if (enmascarado) {
            valorTotal = BigDecimal.ZERO.setScale(2, java.math.RoundingMode.HALF_UP);
        }

        return new ResumenBienes(bienes.size(), encontrados, faltantes, pendientes, valorTotal);
    }

    public static class ValidationException extends Exception {
        public ValidationException(String message) {
            super(message);
        }
    }
}
