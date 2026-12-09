# Cambios v4.9 — cuentas empresariales y responsables de carnets

Esta versión adapta la base a una operación interna de RRHH con una cuenta empresarial compartida para `OPERADOR`, cuentas separadas para `ENCARGADO` y `DESARROLLADOR`, y responsables reales tomados del catálogo `personal_atencion`.

## Reglas nuevas

- Una cuenta `OPERADOR` puede crearse sin `id_persona`; JavaFX debe elegir una persona activa al iniciar turno.
- `visitas.id_persona` conserva quién atendió toda la visita.
- Cada emisión de carné exige `id_persona_impresion`, que puede ser distinta de quien atendió.
- Las personas se desactivan, no se borran. No se puede desactivar una persona ligada a una cuenta activa.
- BCrypt debe tener costo 12 o superior. Solo el rol técnico administrativo puede ejecutar `sp_cambiar_clave`.

## Procedimientos nuevos

| Procedimiento | Uso |
|---|---|
| `sp_listar_personal_turno()` | Lista las personas activas para el selector de turno y de impresión. |
| `sp_crear_personal_atencion(...)` | Agrega una persona al catálogo. |
| `sp_actualizar_personal_atencion(...)` | Corrige un nombre sin borrar su historial. |
| `sp_cambiar_estado_personal_atencion(...)` | Activa o desactiva una persona sin borrar registros pasados. |

## Cambio en líneas JSON de visita

Cada línea que entrega un material marcado como carné requiere ahora:

```json
{
  "id_material": "CARNET-001",
  "tipo_movimiento": "ENTREGA",
  "cantidad": 1,
  "codigo_carnet": "RRHH-001",
  "id_persona_impresion": 7
}
```

Las líneas que no son carnets no llevan `id_persona_impresion`.

Una visita puede llevar varias líneas del mismo material-carné: cada carné es una línea individual, con su código y su persona impresora. Así una misma visita puede registrar, por ejemplo, diez carnets impresos por una o varias trabajadoras.

Para permitirlo, `uq_detalle_visita_linea` se reemplaza por el índice no único `idx_detalle_visita_linea`. No se pierde información: únicamente deja de prohibirse un segundo movimiento físico igual dentro de la misma visita.

## Validación aislada

La regresión completa pasó el 16-nov-2026 en MySQL 8.0.46:

- 18 tablas, 30 triggers, 4 vistas y 18 procedimientos.
- Una cuenta `OPERADOR` sin persona vinculada registró una visita atendida por una persona de turno.
- La misma visita emitió dos carnets del mismo material con dos impresoras distintas.
- Faltante de impresora e impresora inactiva produjeron error y cero visitas nuevas.
- BCrypt de costo 10 fue rechazado; costo 12 fue aceptado.
- `v_control_stock` quedó sin diferencias.

## Migración en producción pendiente

La base principal fue comprobada el 16-nov-2026: `carnet_emitido` tiene cero filas. Por eso la migración agrega `id_persona_impresion` como obligatorio sin inventar impresoras históricas. Si otro entorno tuviera carnets emitidos, el script se detiene antes de modificarlo.

Orden de instalación después de una regresión correcta:

```sql
use inventario_recursos_humanos_in4av;
source cambios/v4_9_cuentas_compartidas_y_carnets.sql;
source 08_procedimientos_operacion.sql;
source 09_procedimiento_visita_idempotente.sql;
source 13_procedimientos_usuarios.sql;
source 14_procedimientos_catalogo_personal.sql;
source 07_permisos_plantilla.sql;
```

Todavía no se crean nombres reales ni contraseñas reales en SQL. JavaFX hará el bootstrap de las cuentas con hashes BCrypt generados localmente.

La instalación principal pasó el 16-nov-2026 con 18 tablas, 30 triggers, 4 vistas, 18 procedimientos, cero carnets históricos y stock consistente. El único ajuste posterior fue revocar el `SELECT` directo heredado de v4.8 sobre `personal_atencion` para que OPERADOR consulte exclusivamente `sp_listar_personal_turno()`.
