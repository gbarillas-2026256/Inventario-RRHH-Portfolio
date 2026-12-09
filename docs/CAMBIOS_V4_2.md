# v4.2 — Carnets livianos, mermas y renglón

## Qué incorpora

- `visitas.renglon`: texto de tres dígitos, para conservar valores como `011`, `022` y `029` sin perder ceros.
- `materiales.es_carnet`: identifica el material que representa carnets en blanco.
- `carnet_emitido`: registra el código cuando se entrega un carnet. No existe un catálogo previo de códigos disponibles.
- `mermas`: registra impresiones fallidas, daños u otras pérdidas operativas. Si ya existe código, se guarda; si el daño ocurre antes de imprimirlo, queda vacío.
- `kardex.MERMA`: descuenta stock y queda ligado a una merma concreta.

Una emisión solo puede corresponder a una entrega unitaria de un material marcado como carnet. Un código no puede estar a la vez emitido y marcado como merma. Las emisiones y mermas son inmutables; una corrección se hace con un movimiento nuevo y, si afecta stock, con un `AJUSTE` autorizado.

## Aplicación

En la base real v4.1, primero haz un respaldo. En `mysql>`:

```sql
use inventario_recursos_humanos_in4av;
source cambios/v4_2_carnets_livianos_y_mermas.sql;
```

El script debe finalizar mostrando **18 tablas, 30 triggers y 4 vistas**. Se ejecuta una vez. Los `DROP CHECK` del script sustituyen tres validaciones del kardex para aceptar el nuevo tipo `MERMA`; no borran registros ni alteran saldos.

Para una base nueva, `00_ejecutar_todo.sql` ya aplica v4.2 después de cargar los bienes.

## Prueba

Para ejecutar toda la regresión desde cero, abre una terminal en `database` y corre:

```bash
mysql -u root -p --force --default-character-set=utf8mb4 < pruebas/ejecutar_pruebas_v4_2.sql 2>&1 | tee resultado_pruebas_v4_2.txt
```

El archivo reinicia solamente `inventario_rrhh_prueba`; no toca `inventario_recursos_humanos_in4av`. La validación original de v4.2 tenía 30 errores esperados: 15 de v4, 8 de v4.1, 6 de v4.2 y 1 de la prueba transaccional. Desde v4.3 el mismo ejecutor también prueba la idempotencia y debe terminar con 18 tablas, 30 triggers, 4 vistas, **5 procedimientos**, cero filas en `v_control_stock` y `visitas_creadas_por_error = 0`. El detalle de v4.3 está en `CAMBIOS_V4_3.md`.

### Resultado validado

El 10-nov-2026 se ejecutó la regresión completa en MySQL 8.0.46. Los 30 errores esperados aparecieron en sus casos de prueba. El resultado final fue 18 tablas, 30 triggers, 4 vistas y 4 procedimientos; `v_control_stock` no devolvió diferencias y el intento con código de carnet repetido dejó `visitas_creadas_por_error = 0`.

## Lo que sigue

`08_procedimientos_operacion.sql` ya contiene la primera entrega: visita completa, emisión de carnet, merma, comprobante y búsqueda. Faltan los procedimientos de compras, administración, reportes y verificación de bienes. La búsqueda se resuelve sobre `visitas` por fecha, ID y nombre o apellidos; no se agregará un catálogo externo de empleados.
