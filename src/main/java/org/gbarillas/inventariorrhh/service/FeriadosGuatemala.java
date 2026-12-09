package org.gbarillas.inventariorrhh.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Genera los feriados nacionales y asuetos institucionales del Congreso
 * de la República para un año determinado.
 *
 * <p>Los feriados nacionales se basan en el artículo 127 del Código de
 * Trabajo de Guatemala y en el Decreto 19-2018 (traslado del Día del
 * Ejército). La feria local corresponde al 15 de agosto en la Ciudad de
 * Guatemala. Los asuetos del Congreso son los días de descanso internos
 * que la institución suele conceder (Miércoles Santo, traslado de Todos
 * los Santos y receso de fin de año); se compararán con el calendario
 * interno oficial cuando esté disponible.</p>
 */
public final class FeriadosGuatemala {

    public static final String TIPO_FERIADO_NACIONAL = "FERIADO_NACIONAL";
    public static final String TIPO_ASUETO_CONGRESO = "ASUETO_CONGRESO";
    public static final String TIPO_FERIA_LOCAL = "FERIA_LOCAL";

    private static final DateTimeFormatter FMT_DIA_MES = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private FeriadosGuatemala() {
    }

    /**
     * Evento predeterminado que se sembrará en el calendario.
     */
    public record EventoPredeterminado(
            String titulo,
            String descripcion,
            LocalDate inicio,
            LocalDate fin,
            String tipoEvento,
            String aplicaA) {
    }

    /**
     * Devuelve todos los feriados y asuetos predeterminados para el año.
     * El resultado es determinista y no contiene duplicados.
     */
    public static List<EventoPredeterminado> paraAnio(int anio) {
        if (anio < 1900 || anio > 2200) {
            throw new IllegalArgumentException("Año fuera de rango: " + anio);
        }

        List<EventoPredeterminado> eventos = new ArrayList<>();

        LocalDate pascua = calcularPascua(anio);
        LocalDate miercolesSanto = pascua.minusDays(4);
        LocalDate juevesSanto = pascua.minusDays(3);
        LocalDate viernesSanto = pascua.minusDays(2);
        LocalDate sabadoSanto = pascua.minusDays(1);

        // ── Feriados nacionales (Código de Trabajo, art. 127) ──
        eventos.add(nacional("Año Nuevo",
                "Asueto nacional (Código de Trabajo, art. 127).",
                LocalDate.of(anio, 1, 1)));
        eventos.add(nacional("Jueves Santo",
                "Semana Santa; asueto nacional (art. 127).",
                juevesSanto));
        eventos.add(nacional("Viernes Santo",
                "Semana Santa; asueto nacional (art. 127).",
                viernesSanto));
        eventos.add(nacional("Sábado Santo",
                "Semana Santa; asueto nacional (art. 127).",
                sabadoSanto));
        eventos.add(nacional("Día del Trabajo",
                "Día Internacional del Trabajo; asueto nacional (art. 127).",
                LocalDate.of(anio, 5, 1)));

        LocalDate diaEjercitoOficial = LocalDate.of(anio, 6, 30);
        LocalDate diaEjercito = trasladarDiaEjercito(diaEjercitoOficial);
        String descripcionEjercito = "Día del Ejército (30 de junio)";
        if (!diaEjercito.equals(diaEjercitoOficial)) {
            descripcionEjercito += ", trasladado al "
                    + diaEjercito.format(FMT_DIA_MES)
                    + " conforme al Decreto 19-2018";
        }
        eventos.add(nacional("Día del Ejército", descripcionEjercito + ".", diaEjercito));

        eventos.add(nacional("Independencia",
                "Día de la Independencia (15 de septiembre); asueto nacional.",
                LocalDate.of(anio, 9, 15)));
        eventos.add(nacional("Revolución",
                "Día de la Revolución (20 de octubre); asueto nacional.",
                LocalDate.of(anio, 10, 20)));
        eventos.add(nacional("Todos los Santos",
                "Día de Todos los Santos (1 de noviembre); asueto nacional.",
                LocalDate.of(anio, 11, 1)));
        eventos.add(nacional("Nochebuena",
                "Asueto nacional a partir del mediodía (art. 127).",
                LocalDate.of(anio, 12, 24)));
        eventos.add(nacional("Navidad",
                "Navidad; asueto nacional (art. 127).",
                LocalDate.of(anio, 12, 25)));
        eventos.add(nacional("Fin de Año",
                "Asueto nacional a partir del mediodía (art. 127).",
                LocalDate.of(anio, 12, 31)));

        // ── Feria local de la Ciudad de Guatemala ──
        eventos.add(new EventoPredeterminado(
                "Feria Asunción",
                "Feria local de la Ciudad de Guatemala (Virgen de la Asunción).",
                LocalDate.of(anio, 8, 15),
                LocalDate.of(anio, 8, 15),
                TIPO_FERIA_LOCAL,
                "CIUDAD_CAPITAL"));

        // ── Asuetos internos del Congreso ──
        eventos.add(new EventoPredeterminado(
                "Miércoles Santo",
                "Asueto institucional del Congreso durante la Semana Santa.",
                miercolesSanto,
                miercolesSanto,
                TIPO_ASUETO_CONGRESO,
                "CONGRESO"));

        LocalDate todosLosSantos = LocalDate.of(anio, 11, 1);
        if (todosLosSantos.getDayOfWeek() == DayOfWeek.SATURDAY
                || todosLosSantos.getDayOfWeek() == DayOfWeek.SUNDAY) {
            LocalDate traslado = siguienteDiaHabil(todosLosSantos.plusDays(1));
            eventos.add(new EventoPredeterminado(
                    "Asueto trasladado",
                    "Asueto del Congreso por el Día de Todos los Santos, trasladado al "
                            + traslado.format(FMT_DIA_MES) + ".",
                    traslado,
                    traslado,
                    TIPO_ASUETO_CONGRESO,
                    "CONGRESO"));
        }

        // Receso de fin de año: días hábiles intermedios entre Navidad y Fin de Año.
        LocalDate inicioReceso = siguienteDiaHabil(LocalDate.of(anio, 12, 26));
        LocalDate finReceso = LocalDate.of(anio, 12, 30);
        if (!inicioReceso.isAfter(finReceso)) {
            eventos.add(new EventoPredeterminado(
                    "Receso fin de año",
                    "Receso de fin de año del Congreso (días intermedios entre Navidad y Fin de Año).",
                    inicioReceso,
                    finReceso,
                    TIPO_ASUETO_CONGRESO,
                    "CONGRESO"));
        }

        return eventos;
    }

    private static EventoPredeterminado nacional(String titulo, String descripcion, LocalDate fecha) {
        return new EventoPredeterminado(
                titulo, descripcion, fecha, fecha, TIPO_FERIADO_NACIONAL, "TODOS");
    }

    /**
     * Traslada el Día del Ejército al lunes más cercano, conforme al
     * Decreto 19-2018: si cae martes o miércoles se traslada al lunes
     * anterior; si cae de jueves a domingo, al lunes siguiente.
     */
    static LocalDate trasladarDiaEjercito(LocalDate fecha) {
        return switch (fecha.getDayOfWeek()) {
            case TUESDAY -> fecha.minusDays(1);
            case WEDNESDAY -> fecha.minusDays(2);
            case THURSDAY -> fecha.plusDays(4);
            case FRIDAY -> fecha.plusDays(3);
            case SATURDAY -> fecha.plusDays(2);
            case SUNDAY -> fecha.plusDays(1);
            case MONDAY -> fecha;
        };
    }

    static LocalDate siguienteDiaHabil(LocalDate fecha) {
        LocalDate actual = fecha;
        while (actual.getDayOfWeek() == DayOfWeek.SATURDAY
                || actual.getDayOfWeek() == DayOfWeek.SUNDAY) {
            actual = actual.plusDays(1);
        }
        return actual;
    }

    /**
     * Calcula el Domingo de Pascua con el algoritmo gregoriano de Meeus/Jones/Butcher.
     */
    public static LocalDate calcularPascua(int anio) {
        int a = anio % 19;
        int b = anio / 100;
        int c = anio % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int mes = (h + l - 7 * m + 114) / 31;
        int dia = ((h + l - 7 * m + 114) % 31) + 1;
        return LocalDate.of(anio, mes, dia);
    }
}
