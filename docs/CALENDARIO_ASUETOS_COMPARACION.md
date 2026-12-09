# Comparación del calendario institucional del Congreso

**Estado:** pendiente de recibir el calendario interno oficial del Congreso.
**Última actualización:** 2026-12-06.

## Propósito

`FeriadosGuatemala` genera los feriados nacionales y los asuetos institucionales
del Congreso con reglas conocidas. Cuando la institución entregue su calendario
interno oficial, este documento sirve para comparar fecha por fecha y decidir
si se ajusta el código, se corrigen eventos desde la pantalla **Calendario** o
ambos.

## Asuetos institucionales generados actualmente

Estos son los eventos de tipo `ASUETO_CONGRESO` que el sistema sembraría para
cada año. Los feriados nacionales y la feria local no se comparan aquí porque
provienen del Código de Trabajo, del Decreto 19-2018 y de la feria de la Ciudad
de Guatemala.

### 2026

| Evento generado | Fecha generada | Fecha oficial | ¿Coincide? | Observaciones |
|---|---|---|---|---|
| Miércoles Santo | 2026-04-01 | | | |
| Asueto trasladado (Todos los Santos) | 2026-11-02 | | | |
| Receso fin de año | 2026-12-28 a 2026-12-30 | | | |
| Otro asueto oficial | — | | | |

### 2027

| Evento generado | Fecha generada | Fecha oficial | ¿Coincide? | Observaciones |
|---|---|---|---|---|
| Miércoles Santo | 2027-03-24 | | | |
| Asueto trasladado (Todos los Santos) | No aplica (1 de noviembre es lunes) | | | |
| Receso fin de año | 2027-12-27 a 2027-12-30 | | | |
| Otro asueto oficial | — | | | |

## Cómo comparar cuando llegue el calendario oficial

1. Pedir el calendario interno oficial del Congreso para el año correspondiente.
2. Completar las columnas **Fecha oficial**, **¿Coincide?** y **Observaciones**.
3. Si la diferencia es un ajuste puntual de un año, corregirlo desde la pantalla
   **Calendario → Administración** (crear, editar o desactivar el evento).
4. Si la diferencia es una regla permanente (por ejemplo, el receso de fin de año
   siempre empieza en otra fecha), actualizar `FeriadosGuatemala` y sus pruebas.
5. Ejecutar `mvn test` y la regresión SQL antes de publicar el cambio.
6. Actualizar este documento y la sección 12 de `docs/ESTADO_ACTUAL_PARA_IA.md`.

## Notas

- La siembra es idempotente por tipo y fecha: no duplica eventos ya existentes.
- Para TESTER el calendario se muestra vacío; la siembra devuelve 0.
- Los feriados nacionales se basan en el artículo 127 del Código de Trabajo y en
  el Decreto 19-2018 (traslado del Día del Ejército).
