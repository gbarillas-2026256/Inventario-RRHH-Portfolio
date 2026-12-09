# Cambios v4.7 — carga inicial trazable

Se agrega `sp_crear_material_inicial`. Solo un usuario activo con rol `ENCARGADO` o `DESARROLLADOR` puede crear un material. La operación inserta el material con saldo cero, registra su cantidad inicial como un `AJUSTE` de kardex y actualiza el saldo dentro de la misma transacción.

La rutina exige usuario, persona responsable, código y nombre válidos, cantidad, indicador de carné, precio opcional y motivo. Si una validación o inserción falla, hace rollback; nunca queda un material con stock sin kardex.

## Bootstrap de una base vacía

La base principal no tenía usuarios ni personal de atención. El script único `inicializacion/01_crear_identidad_carga_inicial.sql` crea la identidad de auditoría `carga_inicial` solamente si ambas tablas están vacías. No crea una cuenta de MySQL ni contiene una contraseña utilizable. Cuando existan usuarios reales, esa identidad se debe desactivar, no borrar.

## Validación aislada requerida

Antes de instalar v4.7 en la base principal, desde `mysql>` y parado en la carpeta `database`:

```sql
source pruebas/ejecutar_pruebas_v4_2.sql;
```

El caso P01 debe crear `MAT-V47` con stock `5` y kardex acumulado `5`. P02 debe mostrar `ERROR 1644` por motivo vacío y la consulta posterior debe devolver cero materiales inválidos. El resumen final debe mostrar 18 tablas, 30 triggers, 4 vistas y 8 procedimientos, con `v_control_stock` vacío.

## Resultado validado

El 12-nov-2026, la regresión en `inventario_rrhh_prueba` confirmó P01 con `MAT-V47 = 5` y kardex acumulado `5`. El informe mensual mostró saldo inicial `0`, entradas `5`, salidas `0` y saldo final `5`. P02 devolvió el `ERROR 1644` esperado y dejó cero materiales inválidos. El cierre fue 18 tablas, 30 triggers, 4 vistas, 8 procedimientos, cero diferencias en `v_control_stock` y cero visitas creadas por error.

## Instalación y validación principal

El 12-nov-2026 se instaló v4.7 en `inventario_recursos_humanos_in4av`. El bootstrap creó `carga_inicial` con `id_usuario = 1` e `id_persona = 1`; no es una cuenta MySQL y su hash no corresponde a una contraseña conocida.

Se registró el primer material de demostración: `MAT-DEMO-01` — `Mouse Óptico USB`, cinco unidades, no carné y precio pendiente. Kardex contiene un único `AJUSTE` de `0` a `5` con el motivo de carga inicial física. El informe mensual devolvió saldo inicial `0`, entradas `5`, salidas `0` y saldo final `5`. `v_control_stock` quedó vacío.

## Instalación autorizada después de la prueba

Una vez validada la regresión, ejecutar como administrador:

```sql
use inventario_recursos_humanos_in4av;
source inicializacion/01_crear_identidad_carga_inicial.sql;
source 12_procedimiento_material_inicial.sql;
source 07_permisos_plantilla.sql;

call sp_crear_material_inicial(
    1, 1, 'MAT-DEMO-01', 'Mouse Óptico USB',
    5, false, null, 'Carga inicial de demostración'
);

call sp_listar_inventario_mensual(curdate());
select * from v_control_stock where diferencia <> 0;
```

El `1, 1` es válido únicamente porque el bootstrap crea la primera persona y el primer usuario. Si el bootstrap devuelve otros IDs, se sustituyen en la llamada.
