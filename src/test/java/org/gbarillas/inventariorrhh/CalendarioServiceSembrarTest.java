package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.gbarillas.inventariorrhh.model.EventoCalendarioItem;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.repository.CalendarioRepository;
import org.gbarillas.inventariorrhh.service.CalendarioService;
import org.junit.jupiter.api.Test;

/**
 * Pruebas de la siembra de feriados y asuetos sin tocar MySQL.
 */
public class CalendarioServiceSembrarTest {

    private UserSession encargado() {
        return new UserSession(4, "enc1", Role.MANAGER, 4, "Encargado Uno");
    }

    private UserSession operador() {
        return new UserSession(2, "op1", Role.OPERATOR, 2, "Operador Uno");
    }

    private static class RepoSembrar extends CalendarioRepository {
        final List<EventoCalendarioItem> existentes = new ArrayList<>();
        final List<String> creados = new ArrayList<>();

        RepoSembrar() {
            super(null);
        }

        @Override
        public List<EventoCalendarioItem> listarEventos(int mes, int anio) {
            YearMonth ym = YearMonth.of(anio, mes);
            return existentes.stream()
                    .filter(e -> e.getFechaInicio() != null && e.getFechaFin() != null)
                    .filter(e -> !e.getFechaInicio().isAfter(ym.atEndOfMonth())
                            && !e.getFechaFin().isBefore(ym.atDay(1)))
                    .toList();
        }

        @Override
        public int crearEvento(String titulo, String descripcion,
                               LocalDate fechaInicio, LocalDate fechaFin,
                               String tipoEvento, String aplicaA, int idUsuario) {
            int id = creados.size() + 1;
            creados.add(tipoEvento + "|" + titulo + "|" + fechaInicio + "|" + fechaFin);
            existentes.add(new EventoCalendarioItem(
                    id, titulo, descripcion, fechaInicio, fechaFin,
                    tipoEvento, aplicaA, true, "enc1", "Encargado Uno",
                    LocalDateTime.now()));
            return id;
        }
    }

    private EventoCalendarioItem evento(String titulo, LocalDate fecha, String tipo) {
        return new EventoCalendarioItem(99, titulo, "", fecha, fecha,
                tipo, "TODOS", true, "enc1", "Encargado Uno", LocalDateTime.now());
    }

    @Test
    public void siembraLosDieciseisEventosDe2026() throws Exception {
        RepoSembrar repo = new RepoSembrar();
        CalendarioService service = new CalendarioService(repo);

        int creados = service.sembrarPredeterminados(encargado(), 2026, false);

        assertEquals(16, creados);
        assertEquals(16, repo.creados.size());
        assertTrue(repo.creados.stream().anyMatch(s -> s.contains("Receso fin de año")));
        assertTrue(repo.creados.stream().anyMatch(s -> s.contains("Asueto trasladado")));
    }

    @Test
    public void segundoIntentoNoDuplicaNada() throws Exception {
        RepoSembrar repo = new RepoSembrar();
        CalendarioService service = new CalendarioService(repo);

        service.sembrarPredeterminados(encargado(), 2026, true);
        int creados = service.sembrarPredeterminados(encargado(), 2026, true);

        assertEquals(0, creados);
        assertEquals(16, repo.creados.size());
    }

    @Test
    public void siExisteAnioNuevoNoSeRevisanLosDemasMeses() throws Exception {
        RepoSembrar repo = new RepoSembrar();
        repo.existentes.add(evento("Año Nuevo", LocalDate.of(2026, 1, 1), "FERIADO_NACIONAL"));
        CalendarioService service = new CalendarioService(repo);

        int creados = service.sembrarPredeterminados(encargado(), 2026, false);

        assertEquals(0, creados);
        assertEquals(0, repo.creados.size());
    }

    @Test
    public void alForzarSoloCreaLosFaltantes() throws Exception {
        RepoSembrar repo = new RepoSembrar();
        repo.existentes.add(evento("Independencia", LocalDate.of(2026, 9, 15), "FERIADO_NACIONAL"));
        CalendarioService service = new CalendarioService(repo);

        int creados = service.sembrarPredeterminados(encargado(), 2026, true);

        assertEquals(15, creados);
        assertTrue(repo.creados.stream().noneMatch(s -> s.contains("|Independencia|")));
    }

    @Test
    public void unEventoDelMismoTipoQueCubreLaFechaEvitaDuplicado() throws Exception {
        RepoSembrar repo = new RepoSembrar();
        repo.existentes.add(new EventoCalendarioItem(
                50, "Feriado renombrado", "", LocalDate.of(2026, 9, 14),
                LocalDate.of(2026, 9, 16), "FERIADO_NACIONAL", "TODOS",
                true, "enc1", "Encargado Uno", LocalDateTime.now()));
        CalendarioService service = new CalendarioService(repo);

        int creados = service.sembrarPredeterminados(encargado(), 2026, true);

        assertEquals(15, creados);
    }

    @Test
    public void operadorNoPuedeSembrar() {
        CalendarioService service = new CalendarioService(new RepoSembrar());

        assertThrows(IllegalArgumentException.class,
                () -> service.sembrarPredeterminados(operador(), 2026, false));
    }

    @Test
    public void sesionNulaNoPuedeSembrar() {
        CalendarioService service = new CalendarioService(new RepoSembrar());

        assertThrows(IllegalArgumentException.class,
                () -> service.sembrarPredeterminados(null, 2026, false));
    }
}
