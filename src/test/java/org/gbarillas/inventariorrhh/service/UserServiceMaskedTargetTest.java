package org.gbarillas.inventariorrhh.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.gbarillas.inventariorrhh.config.AppConfig;
import org.gbarillas.inventariorrhh.config.Db;
import org.gbarillas.inventariorrhh.model.Role;
import org.gbarillas.inventariorrhh.model.UserSession;
import org.gbarillas.inventariorrhh.model.UserSummary;
import org.gbarillas.inventariorrhh.repository.UserRepository;
import org.gbarillas.inventariorrhh.security.PasswordHasher;
import org.gbarillas.inventariorrhh.service.UserService.ValidationException;
import org.junit.jupiter.api.Test;

/**
 * H-04: una sesión enmascarada (cuenta Tester) no puede administrar
 * usuarios ni personal reales aunque conozca sus identificadores.
 */
public class UserServiceMaskedTargetTest {

    private static final UserSession TESTER =
            new UserSession(5, "Tester_TxT", Role.DEVELOPER, 5, "Tester de Prueba RRHH", true);
    private static final UserSession ADMIN =
            new UserSession(1, "admin.real", Role.DEVELOPER, 1, "Admin Real", false);

    private Db dummyDb() {
        Properties p = new Properties();
        p.setProperty("db.host", "127.0.0.1");
        p.setProperty("db.port", "1");
        p.setProperty("db.name", "dummy");
        p.setProperty("db.user", "dummy");
        p.setProperty("db.password", "dummy");
        return new Db(AppConfig.fromProperties(p));
    }

    private static UserSummary user(int id, String username, int personId) {
        return new UserSummary(id, username, username, Role.OPERATOR, true, personId, username);
    }

    private static class FakeUserRepository extends UserRepository {
        private final List<UserSummary> users;
        int creacionesUsuarios;
        int actualizaciones;
        int cambiosEstado;
        int eliminaciones;
        int personasCreadas;
        int personasActualizadas;
        int personasEstado;

        FakeUserRepository(Db db, List<UserSummary> users) {
            super(db);
            this.users = new ArrayList<>(users);
        }

        @Override
        public List<UserSummary> listarUsuarios(int idUsuarioAdmin, int idPersonaAdmin) {
            return users;
        }

        @Override
        public int crearUsuario(int idUsuarioAdmin, int idPersonaAdmin, String nombreCompleto,
                                String username, String passwordHash, Role role) {
            creacionesUsuarios++;
            return 99;
        }

        @Override
        public void actualizarUsuario(int idUsuarioAdmin, int idPersonaAdmin,
                                      int idUsuarioDestino, String username, Role role) {
            actualizaciones++;
        }

        @Override
        public void cambiarEstadoUsuario(int idUsuarioAdmin, int idPersonaAdmin,
                                         int idUsuarioDestino, boolean activo) {
            cambiosEstado++;
        }

        @Override
        public void eliminarUsuario(int idUsuarioAdmin, int idPersonaAdmin, int idUsuarioDestino) {
            eliminaciones++;
        }

        @Override
        public int crearPersonalAtencion(int idUsuarioAdmin, int idPersonaAdmin, String nombreCompleto) {
            personasCreadas++;
            return 99;
        }

        @Override
        public void actualizarPersonalAtencion(int idUsuarioAdmin, int idPersonaAdmin,
                                               int idPersonaDestino, String nombreCompleto) {
            personasActualizadas++;
        }

        @Override
        public void cambiarEstadoPersonalAtencion(int idUsuarioAdmin, int idPersonaAdmin,
                                                  int idPersonaDestino, boolean activo) {
            personasEstado++;
        }
    }

    private FakeUserRepository repoConRealYTester() {
        return new FakeUserRepository(dummyDb(), List.of(
                user(1, "admin.real", 1),
                user(9, "lucy.morales", 9),
                user(7, "Tester_Demo", 7)
        ));
    }

    @Test
    public void testSesionEnmascaradaRechazaActualizarUsuarioReal() {
        FakeUserRepository repo = repoConRealYTester();
        UserService service = new UserService(repo, new PasswordHasher());

        ValidationException ex = assertThrows(ValidationException.class, () ->
                service.actualizarUsuario(TESTER, 9, "Tester_Editado", Role.OPERATOR, null));

        assertEquals("En el modo de prueba solo puede administrar cuentas cuyo usuario empiece con 'Tester'.",
                ex.getMessage());
        assertEquals(0, repo.actualizaciones);
    }

    @Test
    public void testSesionEnmascaradaPermiteActualizarUsuarioTester() {
        FakeUserRepository repo = repoConRealYTester();
        UserService service = new UserService(repo, new PasswordHasher());

        assertDoesNotThrow(() ->
                service.actualizarUsuario(TESTER, 7, "Tester_Editado", Role.DEVELOPER, null));

        assertEquals(1, repo.actualizaciones);
    }

    @Test
    public void testSesionEnmascaradaRechazaCambiarEstadoUsuarioReal() {
        FakeUserRepository repo = repoConRealYTester();
        UserService service = new UserService(repo, new PasswordHasher());

        assertThrows(ValidationException.class, () ->
                service.cambiarEstadoUsuario(TESTER, 9, true));

        assertEquals(0, repo.cambiosEstado);
    }

    @Test
    public void testSesionEnmascaradaRechazaEliminarUsuarioReal() {
        FakeUserRepository repo = repoConRealYTester();
        UserService service = new UserService(repo, new PasswordHasher());

        assertThrows(ValidationException.class, () ->
                service.eliminarUsuario(TESTER, 9));

        assertEquals(0, repo.eliminaciones);
    }

    @Test
    public void testSesionEnmascaradaPermiteEliminarUsuarioTester() {
        FakeUserRepository repo = repoConRealYTester();
        UserService service = new UserService(repo, new PasswordHasher());

        assertDoesNotThrow(() -> service.eliminarUsuario(TESTER, 7));

        assertEquals(1, repo.eliminaciones);
    }

    @Test
    public void testSesionEnmascaradaRechazaActualizarPersonalReal() {
        FakeUserRepository repo = repoConRealYTester();
        UserService service = new UserService(repo, new PasswordHasher());

        assertThrows(ValidationException.class, () ->
                service.actualizarPersonalAtencion(TESTER, 9, "Tester Persona"));

        assertEquals(0, repo.personasActualizadas);
    }

    @Test
    public void testSesionEnmascaradaPermiteActualizarPersonalTester() {
        FakeUserRepository repo = repoConRealYTester();
        UserService service = new UserService(repo, new PasswordHasher());

        assertDoesNotThrow(() ->
                service.actualizarPersonalAtencion(TESTER, 7, "Tester Persona"));

        assertEquals(1, repo.personasActualizadas);
    }

    @Test
    public void testSesionEnmascaradaRechazaCambiarEstadoPersonalReal() {
        FakeUserRepository repo = repoConRealYTester();
        UserService service = new UserService(repo, new PasswordHasher());

        assertThrows(ValidationException.class, () ->
                service.cambiarEstadoPersonalAtencion(TESTER, 9, false));

        assertEquals(0, repo.personasEstado);
    }

    @Test
    public void testSesionEnmascaradaExigeNombreTesterAlCrearPersonal() {
        FakeUserRepository repo = repoConRealYTester();
        UserService service = new UserService(repo, new PasswordHasher());

        assertThrows(ValidationException.class, () ->
                service.crearPersonalAtencion(TESTER, "Persona Real"));
        assertEquals(0, repo.personasCreadas);

        assertDoesNotThrow(() -> service.crearPersonalAtencion(TESTER, "Tester Persona Nueva"));
        assertEquals(1, repo.personasCreadas);
    }

    @Test
    public void testSesionEnmascaradaExigeNombreTesterAlCrearUsuario() {
        FakeUserRepository repo = repoConRealYTester();
        UserService service = new UserService(repo, new PasswordHasher());

        assertThrows(ValidationException.class, () ->
                service.crearUsuario(TESTER, "Persona Real", "Tester_Nuevo",
                        "ClaveSegura#2026", Role.OPERATOR));
        assertEquals(0, repo.creacionesUsuarios);

        assertDoesNotThrow(() ->
                service.crearUsuario(TESTER, "Tester Nuevo", "Tester_Nuevo",
                        "ClaveSegura#2026", Role.OPERATOR));
        assertEquals(1, repo.creacionesUsuarios);
    }

    @Test
    public void testSesionNormalNoValidaDestinoTester() {
        FakeUserRepository repo = repoConRealYTester();
        UserService service = new UserService(repo, new PasswordHasher());

        assertDoesNotThrow(() ->
                service.actualizarUsuario(ADMIN, 9, "lucy.morales", Role.OPERATOR, null));

        assertEquals(1, repo.actualizaciones);
    }
}
