package org.gbarillas.inventariorrhh;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.gbarillas.inventariorrhh.service.FeriadosGuatemala;
import org.gbarillas.inventariorrhh.service.FeriadosGuatemala.EventoPredeterminado;
import org.junit.jupiter.api.Test;

public class FeriadosGuatemalaTest {

    private static EventoPredeterminado buscar(List<EventoPredeterminado> eventos, String titulo) {
        return buscarOpcional(eventos, titulo)
                .orElseThrow(() -> new AssertionError("No se encontró el evento: " + titulo));
    }

    private static Optional<EventoPredeterminado> buscarOpcional(
            List<EventoPredeterminado> eventos, String titulo) {
        return eventos.stream().filter(e -> e.titulo().equals(titulo)).findFirst();
    }

    @Test
    public void semanaSanta2026() {
        List<EventoPredeterminado> eventos = FeriadosGuatemala.paraAnio(2026);

        assertEquals(LocalDate.of(2026, 4, 1), buscar(eventos, "Miércoles Santo").inicio());
        assertEquals(LocalDate.of(2026, 4, 2), buscar(eventos, "Jueves Santo").inicio());
        assertEquals(LocalDate.of(2026, 4, 3), buscar(eventos, "Viernes Santo").inicio());
        assertEquals(LocalDate.of(2026, 4, 4), buscar(eventos, "Sábado Santo").inicio());
    }

    @Test
    public void semanaSanta2027() {
        List<EventoPredeterminado> eventos = FeriadosGuatemala.paraAnio(2027);

        assertEquals(LocalDate.of(2027, 3, 24), buscar(eventos, "Miércoles Santo").inicio());
        assertEquals(LocalDate.of(2027, 3, 25), buscar(eventos, "Jueves Santo").inicio());
        assertEquals(LocalDate.of(2027, 3, 26), buscar(eventos, "Viernes Santo").inicio());
        assertEquals(LocalDate.of(2027, 3, 27), buscar(eventos, "Sábado Santo").inicio());
    }

    @Test
    public void diaDelEjercitoSeTrasladaAlLunes() {
        assertEquals(LocalDate.of(2026, 6, 29),
                buscar(FeriadosGuatemala.paraAnio(2026), "Día del Ejército").inicio());
        assertEquals(LocalDate.of(2027, 6, 28),
                buscar(FeriadosGuatemala.paraAnio(2027), "Día del Ejército").inicio());
    }

    @Test
    public void feriaLocalEsEl15DeAgosto() {
        EventoPredeterminado feria2026 = buscar(FeriadosGuatemala.paraAnio(2026), "Feria Asunción");
        assertEquals(LocalDate.of(2026, 8, 15), feria2026.inicio());
        assertEquals("FERIA_LOCAL", feria2026.tipoEvento());

        EventoPredeterminado feria2027 = buscar(FeriadosGuatemala.paraAnio(2027), "Feria Asunción");
        assertEquals(LocalDate.of(2027, 8, 15), feria2027.inicio());
    }

    @Test
    public void todosLosSantosSeTrasladaSoloSiCaeFinDeSemana() {
        EventoPredeterminado traslado2026 = buscar(FeriadosGuatemala.paraAnio(2026), "Asueto trasladado");
        assertEquals(LocalDate.of(2026, 11, 2), traslado2026.inicio());
        assertEquals("ASUETO_CONGRESO", traslado2026.tipoEvento());

        assertNull(buscarOpcional(FeriadosGuatemala.paraAnio(2027), "Asueto trasladado").orElse(null));
    }

    @Test
    public void recesoDeFinDeAnioCubreLosDiasIntermedios() {
        EventoPredeterminado receso2026 = buscar(FeriadosGuatemala.paraAnio(2026), "Receso fin de año");
        assertEquals(LocalDate.of(2026, 12, 28), receso2026.inicio());
        assertEquals(LocalDate.of(2026, 12, 30), receso2026.fin());

        EventoPredeterminado receso2027 = buscar(FeriadosGuatemala.paraAnio(2027), "Receso fin de año");
        assertEquals(LocalDate.of(2027, 12, 27), receso2027.inicio());
        assertEquals(LocalDate.of(2027, 12, 30), receso2027.fin());
    }

    @Test
    public void feriadosNacionalesPrincipales() {
        List<EventoPredeterminado> eventos = FeriadosGuatemala.paraAnio(2026);

        assertEquals(LocalDate.of(2026, 1, 1), buscar(eventos, "Año Nuevo").inicio());
        assertEquals(LocalDate.of(2026, 5, 1), buscar(eventos, "Día del Trabajo").inicio());
        assertEquals(LocalDate.of(2026, 9, 15), buscar(eventos, "Independencia").inicio());
        assertEquals(LocalDate.of(2026, 10, 20), buscar(eventos, "Revolución").inicio());
        assertEquals(LocalDate.of(2026, 11, 1), buscar(eventos, "Todos los Santos").inicio());
        assertEquals(LocalDate.of(2026, 12, 24), buscar(eventos, "Nochebuena").inicio());
        assertEquals(LocalDate.of(2026, 12, 25), buscar(eventos, "Navidad").inicio());
        assertEquals(LocalDate.of(2026, 12, 31), buscar(eventos, "Fin de Año").inicio());
    }

    @Test
    public void cantidadesEsperadasSinDuplicados() {
        List<EventoPredeterminado> eventos2026 = FeriadosGuatemala.paraAnio(2026);
        List<EventoPredeterminado> eventos2027 = FeriadosGuatemala.paraAnio(2027);

        assertEquals(16, eventos2026.size());
        assertEquals(15, eventos2027.size());

        for (List<EventoPredeterminado> eventos : List.of(eventos2026, eventos2027)) {
            long distintos = eventos.stream()
                    .map(e -> e.tipoEvento() + "|" + e.inicio() + "|" + e.fin())
                    .distinct()
                    .count();
            assertEquals(eventos.size(), distintos, "No debe haber eventos duplicados");
            assertTrue(eventos.stream().allMatch(e -> !e.fin().isBefore(e.inicio())));
            assertNotNull(eventos.get(0).titulo());
        }
    }

    @Test
    public void pascuaConocida() {
        assertEquals(LocalDate.of(2026, 4, 5), FeriadosGuatemala.calcularPascua(2026));
        assertEquals(LocalDate.of(2027, 3, 28), FeriadosGuatemala.calcularPascua(2027));
        assertEquals(LocalDate.of(2028, 4, 16), FeriadosGuatemala.calcularPascua(2028));
    }
}
