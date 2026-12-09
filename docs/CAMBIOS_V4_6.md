# Cambios v4.6 — inventario mensual de materiales

Se agrega `sp_listar_inventario_mensual(p_mes)`. Devuelve una fila por material activo de la única bodega RRHH con `No.`, `Código`, `Material`, `Saldo inicial`, `Entradas`, `Salidas` y `Saldo final`.

El mes acepta cualquier fecha del período a consultar. El saldo inicial es el último saldo de kardex anterior al primer día del mes. Las entradas son todos los movimientos positivos del mes y las salidas son el valor absoluto de todos los negativos; así los ajustes se contabilizan según su signo. El saldo final es la suma del saldo inicial y los movimientos del período.

No crea movimientos, no altera existencias ni registra el archivo Excel como reporte emitido. `RECEPCIÓN` y `CAFETERÍA` no tienen salida propia: son ubicaciones internas y el modelo actual tiene una única bodega RRHH.

## Validación aislada

Desde la carpeta `database`, abrir MySQL y ejecutar la regresión completa sobre la base desechable:

```powershell
cd <ruta-del-proyecto>\database
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p --force --default-character-set=utf8mb4
```

Ya dentro del indicador `mysql>`, ejecutar:

```sql
source pruebas/ejecutar_pruebas_v4_2.sql;
```

El caso I01 crea únicamente en `inventario_rrhh_prueba` el material `REP-V46`: espera saldo inicial `10`, entradas `4`, salidas `3` y saldo final `11`. I02 debe producir `ERROR 1644` al enviar un mes nulo. El resumen final debe mostrar 18 tablas, 30 triggers, 4 vistas y 7 procedimientos, sin filas en `v_control_stock`.

## Resultado validado

El 12-nov-2026, en MySQL 8.0.46 y sobre `inventario_rrhh_prueba`, I01 devolvió `REP-V46` con saldo inicial `10`, entradas `4`, salidas `3` y saldo final `11`. I02 devolvió el `ERROR 1644` esperado. La regresión completa terminó con 18 tablas, 30 triggers, 4 vistas, 7 procedimientos, cero diferencias en `v_control_stock` y cero visitas creadas por el caso fallido. Los demás errores del registro corresponden a pruebas negativas ya previstas.

## Instalación principal

El 12-nov-2026 se ejecutaron `11_procedimiento_inventario_mensual.sql` y `07_permisos_plantilla.sql` sobre `inventario_recursos_humanos_in4av`. La base confirmó 7 procedimientos y `v_control_stock` no devolvió diferencias.

La primera llamada real al listado devolvió cero filas. Esto es correcto mientras no existan materiales activos en la base principal; cuando se registre el primer material y su movimiento inicial de kardex, se debe repetir la consulta para validar la salida no vacía sin insertar datos artificiales.

## Instalación posterior a la validación

Conectar como administrador a la base principal y ejecutar, desde la carpeta `database`:

```sql
use inventario_recursos_humanos_in4av;
source 11_procedimiento_inventario_mensual.sql;
source 07_permisos_plantilla.sql;
```

Después comprobar una consulta real, sin insertar datos de prueba:

```sql
call sp_listar_inventario_mensual(curdate());
select * from v_control_stock where diferencia <> 0;
```
