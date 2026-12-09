# v4.3 — Prevención de doble envío en visitas

## Problema que resuelve

Una visita confirmada no se puede anular y descuenta stock. Por eso un doble clic, una demora de red o un reintento de la aplicación no puede crear una segunda visita.

## Cambio aplicado

`visitas.uuid_operacion` guarda el identificador de una única confirmación. Es `UNIQUE` y admite `NULL` para no modificar las visitas históricas. La aplicación genera el valor con `UUID.randomUUID()` una sola vez cuando abre la pantalla **Nueva visita**.

`sp_registrar_visita_idempotente` recibe ese UUID antes de los demás parámetros. Si es una llamada nueva, registra la visita, detalle, carnet, kardex y stock. Si recibe el mismo UUID de la misma cuenta y persona, devuelve el `id_visita` original sin crear otra fila ni modificar el stock.

El procedimiento anterior `sp_registrar_visita` se conserva para no borrar ni reemplazar una rutina instalada. Toda pantalla nueva debe llamar solo a `sp_registrar_visita_idempotente`.

## Aplicación en una base v4.2 existente

Primero hacer un respaldo. Después, desde `database` y con la base correcta seleccionada:

```sql
source cambios/v4_3_idempotencia_visitas.sql;
source 09_procedimiento_visita_idempotente.sql;
```

Por último, ejecutar `07_permisos_plantilla.sql` como administrador después de revisar y provisionar las cuentas técnicas. No crea contraseñas ni usuarios reales.

## Prueba aislada

El ejecutor existente conserva su nombre, pero ahora también valida v4.3:

```sql
source pruebas/ejecutar_pruebas_v4_2.sql;
```

El caso I01/I02 llama dos veces el procedimiento con el mismo UUID. Debe terminar con una sola visita, una sola línea, ambos IDs iguales, stock de `CARNET-V42 = 5` y cero filas en `v_control_stock`.

### Resultado validado

El 11-nov-2026 se ejecutó la regresión ampliada en MySQL 8.0.46. I01/I02 devolvieron el mismo `id_visita` (`11`), dejaron una sola visita y una línea asociada al UUID, y el stock de `CARNET-V42` quedó en `5`. El resumen final mostró 18 tablas, 30 triggers, 4 vistas, 5 procedimientos y cero diferencias en `v_control_stock`.

## Regla para JavaFX

1. Al abrir la pantalla: `String uuid = UUID.randomUUID().toString();`.
2. El botón **Confirmar** se deshabilita antes de iniciar el `Task` de base de datos.
3. Si la red falla después de enviar, el reintento usa el mismo UUID, no genera otro.
4. Al cancelar o abrir una nueva visita, se descarta ese UUID y se genera uno nuevo.

La llave única hace cumplir esta regla aun si dos llamadas alcanzan MySQL al mismo tiempo. [MySQL documenta que un índice `UNIQUE` rechaza claves repetidas](https://dev.mysql.com/doc/refman/8.0/en/create-index.html); el procedimiento transforma ese caso en la devolución de la primera visita.
