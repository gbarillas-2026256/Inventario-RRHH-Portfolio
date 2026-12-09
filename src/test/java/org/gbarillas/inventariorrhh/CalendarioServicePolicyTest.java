package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.SolicitudAusenciaItem;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.repository.CalendarioRepository;
import org.gbarillas.inventariorrhh.service.CalendarioService;
import org.junit.jupiter.api.Test;

/**
 * Pruebas de politica de permisos del modulo de calendario sin tocar MySQL.
 * El repositorio falso captura los argumentos para verificar que el servicio
 * fuerza la persona del operador y bloquea acciones administrativas.
 */
public class CalendarioServicePolicyTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 12, 7);
    private static final LocalDate FIN = LocalDate.of(2026, 12, 8);

    private UserSession operador(int personId) {
        return new UserSession(2, "op1", Role.OPERATOR, personId, "Operador Uno");
    }

    private UserSession encargado() {
        return new UserSession(4, "enc1", Role.MANAGER, 4, "Encargado Uno");
    }

    private static class RepoFalso extends CalendarioRepository {
        int personaSolicitada;
        int usuarioSolicitud;
        int usuarioEvento;
        int usuarioResolucion;
        Integer personaListada;
        int usuarioListado;

        RepoFalso() {
            super(null);
        }

        @Override
        public int crearEvento(String titulo, String descripcion,
                               LocalDate fechaInicio, LocalDate fechaFin,
                               String tipoEvento, String aplicaA, int idUsuario) {
            this.usuarioEvento = idUsuario;
            return 55;
        }

        @Override
        public int solicitarAusencia(int idPersona, String tipoSolicitud,
                                     LocalDate fechaInicio, LocalDate fechaFin,
                                     String motivo, String documentoRef, int idUsuario) {
            this.personaSolicitada = idPersona;
            this.usuarioSolicitud = idUsuario;
            return 77;
        }

        @Override
        public void resolverSolicitud(int idSolicitud, String estadoNuevo,
                                      int idUsuario, String observaciones) {
            this.usuarioResolucion = idUsuario;
        }

        @Override
        public List<SolicitudAusenciaItem> listarSolicitudes(int idUsuario, Integer idPersona,
                                                              String estado, Integer mes,
                                                              Integer anio) {
            this.usuarioListado = idUsuario;
            this.personaListada = idPersona;
            return List.of();
        }
    }

    @Test
    public void operadorSolicitaSoloParaSuPropiaPersona() throws Exception {
        RepoFalso repo = new RepoFalso();
        CalendarioService service = new CalendarioService(repo);

        int id = service.solicitarAusencia(operador(2), 999, "VACACIONES",
                INICIO, FIN, "motivo", null);

        assertEquals(77, id);
        assertEquals(2, repo.personaSolicitada,
                "El servicio debe reemplazar la persona enviada por la del operador");
        assertEquals(2, repo.usuarioSolicitud);
    }

    @Test
    public void operadorNoPuedeRegistrarSuspension() {
        CalendarioService service = new CalendarioService(new RepoFalso());
        assertThrows(IllegalArgumentException.class, () ->
                service.solicitarAusencia(operador(2), 2, "SUSPENSION",
                        INICIO, FIN, null, null));
    }

    @Test
    public void operadorNoPuedeAdministrarEventosNiResolver() {
        CalendarioService service = new CalendarioService(new RepoFalso());

        assertThrows(IllegalArgumentException.class, () ->
                service.crearEvento(operador(2), "Feriado", null, INICIO, FIN,
                        "FERIADO_NACIONAL", "TODOS"));
        assertThrows(IllegalArgumentException.class, () ->
                service.aprobarSolicitud(operador(2), 1, null));
        assertThrows(IllegalArgumentException.class, () ->
                service.eliminarEvento(operador(2), 1));
    }

    @Test
    public void operadorListaSoloSuPropiaPersona() throws Exception {
        RepoFalso repo = new RepoFalso();
        CalendarioService service = new CalendarioService(repo);

        service.listarSolicitudes(operador(2), 999, "TODOS", null, null);

        assertEquals(2, repo.usuarioListado);
        assertEquals(2, repo.personaListada,
                "El filtro de persona debe quedar fijado a la persona del operador");
    }

    @Test
    public void encargadoPuedeCrearEventoYResolverSolicitud() throws Exception {
        RepoFalso repo = new RepoFalso();
        CalendarioService service = new CalendarioService(repo);

        int idEvento = service.crearEvento(encargado(), "Feriado", null,
                INICIO, FIN, "FERIADO_NACIONAL", "TODOS");
        service.aprobarSolicitud(encargado(), 9, "Aprobada");

        assertEquals(55, idEvento);
        assertEquals(4, repo.usuarioEvento);
        assertEquals(4, repo.usuarioResolucion);
    }

    @Test
    public void sesionNulaNoPuedeSolicitarNiListar() {
        CalendarioService service = new CalendarioService(new RepoFalso());

        assertThrows(IllegalArgumentException.class, () ->
                service.solicitarAusencia(null, 2, "VACACIONES",
                        INICIO, FIN, null, null));
        assertThrows(IllegalArgumentException.class, () ->
                service.listarSolicitudes(null, null, "TODOS", null, null));
    }
}
