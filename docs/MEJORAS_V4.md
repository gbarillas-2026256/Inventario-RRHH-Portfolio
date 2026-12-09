# Modelo v4 — Mejoras aplicadas, cómo se hicieron y cómo probarlas

Base: `NEW_DATA_BASE_by_Claude.zip` (v3 del borrador revisado). Resultado: carpeta `inventario_rrhh_v4/`.

> **Estado histórico y validación posterior.** La primera revisión de v4 fue estática. El 10-nov-2026 la regresión completa se ejecutó posteriormente en MySQL 8.0.46, dentro de `inventario_rrhh_prueba`: v4, v4.1, v4.2 y los cuatro procedimientos. El resultado final fue 18 tablas, 30 triggers, 4 vistas, 4 procedimientos y cero diferencias en `v_control_stock`. Esta guía conserva el detalle de las mejoras originales de v4.

## 1. Resumen de las 8 mejoras

| # | Mejora | Dónde vive | Prueba |
|---|---|---|---|
| M1 | Devolución al proveedor ligada a la línea de ingreso; solo resta stock si esa línea sumó stock | tabla `devoluciones_proveedor` + 2 triggers | T13–T17 |
| M2 | Devolución del empleado ligada (opcionalmente) a su entrega de origen | columna `detalle_visita.id_detalle_origen` + CHECK + trigger | T06–T09 |
| M3 | Inmutabilidad real del historial (no solo por convención) | 16 triggers + permisos (`07_permisos_plantilla.sql`) | T10–T12 |
| M4 | Stock = kardex: vista de control y validación de la cadena de saldos | `v_control_stock` + trigger del kardex | T01–T04, T14 |
| M5 | Catálogo `personal_atencion` en vez de texto libre | tabla nueva + FK en 6 tablas | T25 |
| M6 | El reporte de un bien faltante debe ser de tipo FALTA | trigger en `verificaciones_bien` | T22–T24 |
| M7 | Reportes DIARIO/MENSUAL con periodo obligatorio; reporte APROBADO cerrado; transiciones válidas | 2 CHECK + trigger en `reportes` | T18–T21 |
| M8 | Nombres unificados: `user_status` → `activo` | `usuarios` | T26 |

Extras que salieron del trabajo: vista `v_ultima_visita_empleado` (sugerencia de datos del empleado, sin tabla nueva), `07_permisos_plantilla.sql` (usuario de la app con permisos mínimos, sin contraseña real) y `migracion/migracion_desde_v2.sql` (migración por copia).

---

## 2. Cada mejora: problema, cómo se hizo, muestra

### M1 — Devolución al proveedor coherente con el ingreso

**Problema.** En la v3 solo las líneas de ingreso en `BUEN_ESTADO` suman stock. Pero la devolución al proveedor **restaba** stock siempre. Si se devolvía algo que llegó dañado (y nunca sumó), el stock bajaba por algo que nunca estuvo en el inventario.

**Cómo se hizo.**
1. `devoluciones_proveedor` ya no guarda `id_material`; ahora guarda `id_detalle_ingreso` (la línea de donde sale lo que se devuelve). El material se obtiene de esa línea, así que no puede contradecirla.
2. Trigger `trg_devoluciones_proveedor_bi`: rechaza una devolución si la suma de lo ya devuelto más lo nuevo supera lo que ingresó esa línea.
3. Trigger del kardex: una fila `DEVOLUCION_PROVEEDOR` solo se acepta si la línea de origen entró como `BUEN_ESTADO`. Una línea `MAL_ESTADO` se puede devolver, pero queda solo como constancia (sin fila de kardex).

**Muestra** (`02_tablas.sql` y `04_triggers_integridad.sql`):
```sql
create table devoluciones_proveedor (
    id_devolucion      int unsigned not null auto_increment,
    ...
    id_detalle_ingreso int unsigned not null,   -- la línea de ingreso de donde sale
    cantidad           int unsigned not null,
    ...
);
-- en el trigger:
if v_ya + new.cantidad > v_cant_ingreso then
    signal sqlstate '45000' set message_text = 'Se devolveria mas de lo que ingreso en esa linea';
end if;
```
**Resultado esperado** (pruebas): T15 devolver 5 unidades `MAL_ESTADO` → OK y el stock no cambia; T16 intentar que eso reste stock → error; T17 devolver 25 de una línea que ingresó 20 → error.

### M2 — Devolución del empleado ligada a su entrega

**Problema.** Nada impedía que un empleado devolviera más de lo que recibió.

**Cómo se hizo.** Columna opcional `detalle_visita.id_detalle_origen` (auto-referencia a otra línea). Es **opcional** a propósito: un empleado puede devolver algo entregado antes de existir el sistema. Si se indica, el trigger `trg_detalle_visita_bi` valida que (a) el origen sea una `ENTREGA`, (b) sea el mismo material, (c) sea el mismo ID de empleado, (d) lo ya devuelto más lo nuevo no pase de lo entregado. Un CHECK impide usar la columna en líneas que no sean `DEVOLUCION_EMPLEADO`.

**Muestra:**
```sql
add constraint ck_detalle_visita_origen
    check (tipo_movimiento = 'DEVOLUCION_EMPLEADO' or id_detalle_origen is null);
```
**Resultado esperado:** T06 (devolver 11 de 10) → error; T07 (devolver 4) → OK; T08 (usar origen en una ENTREGA) → error 3819; T09 (otro ID de empleado) → error.

### M3 — Inmutabilidad que realmente se cumple

**Problema.** "Entregas inmutables" era una convención: cualquiera con acceso a la base podía hacer `UPDATE` o `DELETE`.

**Cómo se hizo (dos barreras).**
1. **Triggers** `BEFORE UPDATE` y `BEFORE DELETE` en `visitas`, `detalle_visita`, `kardex`, `ingresos`, `detalle_ingreso`, `devoluciones_proveedor`, `historial_reporte` y `verificaciones_bien` (16 en total). Cada uno es una sola sentencia `SIGNAL`, así que no necesitan `DELIMITER`.
2. **Permisos** (`07_permisos_plantilla.sql`): el usuario de la app no recibe `DELETE`, ni `UPDATE` sobre esas tablas, ni `UPDATE` sobre `materiales.cantidad_material`.

**Muestra:**
```sql
create trigger trg_kardex_bu before update on kardex for each row
    signal sqlstate '45000' set message_text =
    'kardex es inmutable: un error se corrige con un movimiento AJUSTE, no editando';
```
Un error se corrige con un movimiento nuevo (`AJUSTE`), igual que en contabilidad. **Resultado esperado:** T10 y T11 → error; T12 (editar el nombre de un material) → OK, porque el catálogo sí se edita.

### M4 — Que el stock nunca se desvíe del kardex

**Problema.** `materiales.cantidad_material` y la suma del kardex son dos fuentes del mismo dato; pueden desviarse.

**Cómo se hizo.**
- Vista `v_control_stock`: muestra, por material, el stock de la tabla, el stock según kardex y la diferencia. **Toda fila con diferencia distinta de cero es un error** a investigar (se pide correrla en las pruebas, siempre).
- Trigger `trg_kardex_bi`: antes de aceptar una fila verifica (1) que `stock_anterior` sea el stock real del material en ese momento (si dos operaciones se cruzan, la segunda falla en vez de pisar el saldo) y (2) que el origen sea coherente: una `ENTREGA` debe apuntar a una línea de visita de tipo `ENTREGA`, del mismo material y con la misma cantidad; un `INGRESO` a una línea `BUEN_ESTADO`, etc.

**Muestra:**
```sql
select * from v_control_stock where diferencia <> 0;   -- debe devolver 0 filas
```
El trigger no actualiza `materiales`: eso lo hará el procedimiento de la Entrega 3 dentro de la misma transacción. **Resultado esperado:** T01 (saldo anterior inventado) y T02 (cantidad distinta de la línea) → error; T03 y T14 → OK; T04 → 0 filas.

### M5 — Catálogo de personal que atiende

**Problema.** `atendido_por` era texto libre: "Juan P." y "Juan Pérez" eran dos personas para un reporte.

**Cómo se hizo.** Tabla `personal_atencion` (`id_persona`, `nombre_completo` único, `activo`). Reemplaza los textos `atendido_por` (visitas, solicitudes, devoluciones, kardex), `recibido_por` (ingresos) y `verificado_por` (verificaciones) por `id_persona` con FK. En la app es un combo: se elige, no se escribe. Nadie se borra: se desactiva. Consecuencia buena: el kardex ya no necesita copiar el texto, y el reporte hace `join` al catálogo.

**Muestra:** `id_persona int unsigned not null` + `foreign key (id_persona) references personal_atencion (id_persona)`. **Resultado esperado:** T25 (persona inexistente) → error 1452.

### M6 — Un faltante solo se enlaza a un reporte FALTA

**Problema.** Un CHECK no puede mirar otra tabla; nada impedía enlazar un faltante a un reporte de tipo `OTRO`.

**Cómo se hizo.** Trigger `trg_verificaciones_bien_bi`: si hay `id_reporte`, busca el reporte y exige `tipo_reporte = 'FALTA'`. El CHECK de la v3 se conserva (FALTANTE ⇔ trae reporte; ENCONTRADO ⇔ trae estado físico).

**Resultado esperado:** T22 → error; T23 → OK; T24 → el bien aparece como `FALTANTE` en `v_bienes_estado`.

### M7 — Reportes: periodo y cierre

**Cómo se hizo.** Dos CHECK: DIARIO y MENSUAL **exigen** `periodo_inicio` y `periodo_fin`; el DIARIO es de un solo día. Trigger `trg_reportes_bu`: un reporte `APROBADO` no se puede modificar y el estado solo sigue `PENDIENTE→OBSERVADO|APROBADO` u `OBSERVADO→PENDIENTE`. Como el kardex es inmutable, un reporte aprobado se puede **volver a generar idéntico** desde el kardex sin guardar una copia.

**Resultado esperado:** T18 → error 3819; T19 → OK; T20 → OK; T21 → error.

### M8 — Nombres

`usuarios.user_status` pasó a `activo`, igual que `materiales.activo` y `personal_atencion.activo`.

---

## 3. Correspondencia de nombres v3 → v4

| Tabla | Columna v3 | Columna v4 |
|---|---|---|
| `usuarios` | `user_status` | `activo` |
| `visitas` | `atendido_por` (texto) | `id_persona` (FK) |
| `solicitudes_compra` | `atendido_por` | `id_persona` |
| `ingresos` | `recibido_por` | `id_persona` |
| `devoluciones_proveedor` | `atendido_por`, `id_material` | `id_persona`, `id_detalle_ingreso` |
| `kardex` | `atendido_por` | `id_persona` |
| `verificaciones_bien` | `verificado_por` | `id_persona` |
| `detalle_visita` | — | `id_detalle_origen` (nueva) |
| (nueva) | — | `personal_atencion` |
| vista `v_bienes_estado` | en `02_tablas.sql` | en `05_vistas.sql` |
| archivos | `04_carga_inicial_bienes.sql` | `06_carga_inicial_bienes.sql` |

La migración v2 se cerró después: apareció su DDL, pero no hubo una base ni datos v2 que importar. El archivo original queda solo como referencia; el detalle está en `docs/MIGRACION_V2_V4.md`.

## 4. Diagrama (Mermaid)

```mermaid
erDiagram
    usuarios ||--o{ visitas : registra
    personal_atencion ||--o{ visitas : atiende
    visitas ||--|{ detalle_visita : tiene
    materiales ||--o{ detalle_visita : "se entrega"
    detalle_visita |o--o{ detalle_visita : "origen de devolucion"
    solicitudes_compra ||--|{ detalle_solicitud_compra : tiene
    materiales ||--o{ detalle_solicitud_compra : "se solicita"
    solicitudes_compra ||--o{ ingresos : "se recibe en"
    ingresos ||--|{ detalle_ingreso : tiene
    materiales ||--o{ detalle_ingreso : llega
    detalle_ingreso ||--o{ devoluciones_proveedor : "se devuelve"
    materiales ||--o{ kardex : historial
    detalle_visita ||--o| kardex : origina
    detalle_ingreso ||--o| kardex : origina
    devoluciones_proveedor ||--o| kardex : origina
    personal_atencion ||--o{ kardex : responsable
    usuarios ||--o{ reportes : emite
    reportes ||--|{ historial_reporte : bitacora
    bienes ||--o{ verificaciones_bien : verifica
    reportes |o--o{ verificaciones_bien : "informa faltante"
    personal_atencion ||--o{ verificaciones_bien : verifica
```

## 5. Cómo ejecutar

1. **Base nueva:** `01` → `02` → `03` → `04` → `05` → `06` (en Workbench, abrir y ejecutar cada archivo en ese orden; con la consola, `mysql < 00_ejecutar_todo.sql` parado en la carpeta).
2. **Delimitadores:** `04_triggers_integridad.sql` usa `delimiter $$`. Workbench lo entiende; la consola también.
3. **Pruebas:** instrucciones en la cabecera de `pruebas/pruebas_integridad.sql` (base desechable `inventario_rrhh_prueba`; correr con `--force`).
4. **Si falla algo:** pegar el mensaje exacto en la conversación. Los scripts no se probaron contra un servidor real: es posible que MySQL 8.0/8.4 rechace alguna sintaxis, y es mejor verlo en la base desechable.

## 6. Estrategia de migración desde la v2 (resumen)

Migración **por copia, sin DROP, TRUNCATE ni DELETE**: la v2 no se toca; la v4 se crea en otra base; el stock entra al kardex como `AJUSTE` "carga inicial"; las contraseñas de la v2 no se copian (se restablecen desde la app); el historial de la v2 queda archivado. Pasos y verificaciones en `migracion/migracion_desde_v2.sql` (plantilla guiada: los `INSERT … SELECT` de usuarios y materiales esperan los nombres de columnas de la v2).

## 7. Decisiones que tomé por ti (corrígeme si no)

- La migración **no importa el historial** de la v2 (queda archivado); el stock entra como ajuste.
- La devolución del empleado ligada a su entrega es **opcional**.
- `ingresos.id_persona` significa "quién recibió el material".
- Se mantiene MySQL 8.0.46 en los scripts, pero **8.0 ya llegó a fin de soporte (30 de abril de 2026)**; recomiendo 8.4 LTS para la versión final (la sintaxis usada existe en 8.4; falta probarla).
