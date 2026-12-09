# Cambios v4.4 — simplificación de datos del empleado

## Decisión

`partida` y `no_contrato` no se usan en el flujo de carnets. `partida` no entra al modelo y v4.4 elimina `visitas.no_contrato`. Cada visita conserva ID, renglón, nombres, apellidos, ubicación y teléfono opcional.

## Migración de una base v4.3

El cambio descarta los valores históricos de `no_contrato`; respaldar la base antes de aplicarlo. Como se recrean vistas y procedimientos, ejecutar como administrador desde la carpeta `database`:

```sql
use inventario_recursos_humanos_in4av;
source cambios/v4_4_eliminar_no_contrato.sql;
source 08_procedimientos_operacion.sql;
source 09_procedimiento_visita_idempotente.sql;
source 07_permisos_plantilla.sql;
```

No ejecutar esta migración aún sobre la base principal: primero debe pasar la regresión aislada `pruebas/ejecutar_pruebas_v4_2.sql`.

## Validación

Validada el 11-nov-2026 en MySQL 8.0.46 sobre `inventario_rrhh_prueba`: `columnas_no_contrato = 0`, `parametros_no_contrato = 0` y el intento de leer la columna devolvió `ERROR 1054` esperado. Se mantuvieron 18 tablas, 30 triggers, 4 vistas, 5 procedimientos, stock coherente e idempotencia de visitas.

## Efecto en la aplicación

Las llamadas a `sp_registrar_visita` y `sp_registrar_visita_idempotente` eliminan el parámetro de contrato. Las pantallas tampoco lo solicitan ni muestran. `renglon` se mantiene para filtrar y emitir la constancia mensual.
