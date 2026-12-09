# Cambios v4.5 — constancia mensual de carnets

`sp_listar_constancia_carnets(p_mes, p_renglon)` genera las filas de la constancia de entrega para Archivo. El mes puede ser cualquier fecha del mes a consultar; el renglón debe tener tres dígitos (`011`, `022` o `029`).

El resultado respeta la estructura útil de la plantilla: número correlativo, ID, primer y segundo apellido, nombres y tarjeta. Filtra por la fecha de emisión del carnet y solo usa registros de `carnet_emitido` del renglón solicitado. Las mermas y devoluciones no generan filas propias; una constancia ya emitida se conserva aunque luego exista una devolución.

No crea movimientos, no modifica stock y no guarda un archivo Excel. La futura aplicación JavaFX exportará el resultado con encabezado, período y fecha de envío; los colores mensuales no se usan.

## Instalación sobre la base principal v4.4

Después de validar la regresión aislada, ejecutar como administrador desde la carpeta `database`:

```sql
use inventario_recursos_humanos_in4av;
source 10_procedimiento_constancia_carnets.sql;
source 07_permisos_plantilla.sql;
```

## Validación

Validada el 11-nov-2026 en MySQL 8.0.46 sobre `inventario_rrhh_prueba`: la constancia del renglón `011` devolvió una única fila, numerada como `1` y con el código `CARNET-V42-001`; el conteo fue `1`. Un renglón incompleto devolvió `ERROR 1644` esperado. La regresión conservó idempotencia, stock coherente y el resumen final de 18 tablas, 30 triggers, 4 vistas y 6 procedimientos.

Instalada el 12-nov-2026 en `inventario_recursos_humanos_in4av`: confirmó 6 procedimientos. La revisión de todos los períodos y renglones no encontró emisiones históricas en `carnet_emitido`; una llamada para octubre de 2026 y renglón `011` devolvió cero filas, correctamente. La salida no vacía se validó en la base aislada; se confirmará otra vez con la primera emisión real, sin insertar datos de prueba en producción.
