# Cambios v5 — cuentas individuales y trazabilidad personal

**Estado:** instalado y verificado en `inventario_recursos_humanos_in4av` el 17-nov-2026, después de crear el respaldo `respaldo-inventario-antes-completar-v5-20261117.sql`.

## Decisión aprobada

Cada persona tendrá una cuenta empresarial individual con su propia contraseña. Los roles de negocio no cambian:

| Rol | Personas previstas |
|---|---|
| `OPERADOR` | Cada trabajadora de operación |
| `ENCARGADO` | Licenciado |
| `DESARROLLADOR` | Desarrollador del sistema |

La cuenta identifica quién inició sesión y quien atendió la visita. Una cuenta ligada a Lucy no puede registrar una visita indicando que atendió Angie. Cada carné sigue permitiendo que la persona impresora sea otra integrante activa del catálogo.

## Reglas nuevas

1. `usuarios.id_persona` pasa a ser obligatorio.
2. Se eliminan las cuentas de operación compartidas.
3. `sp_crear_usuario(...)` exige nombre, crea la persona y la cuenta juntas en una transacción.
4. `sp_actualizar_usuario(...)` permite a `ENCARGADO` o `DESARROLLADOR` cambiar el nombre de usuario y el rol, sin borrar historial.
5. `sp_actualizar_personal_atencion(...)` sigue siendo la única forma de corregir el nombre visible de una persona.
6. `sp_cambiar_estado_usuario(...)` conserva las cuentas de personal que se retira, pero las deja inactivas para que no puedan iniciar sesión.

La trabajadora puede elegir usuario y contraseña durante el alta, pero el alta se abre desde una sesión activa de `ENCARGADO` o `DESARROLLADOR`. No habrá registro público ni libre, porque permitiría que alguien tomara el nombre de otra persona antes que ella.

## Archivos incluidos

| Archivo | Propósito |
|---|---|
| `database/cambios/v5_cuentas_individuales.sql` | Preverifica cuentas sin persona y vuelve obligatoria la relación. |
| `database/13_procedimientos_usuarios.sql` | Reemplaza los procedimientos de usuarios por la versión v5. |
| `database/pruebas/pruebas_usuarios_v5.sql` | Valida cuenta individual, actualización administrativa y rechazo de suplantación. |

## Instalación aplicada en producción

La migración estructural se aplicó primero de forma involuntaria durante una regresión; se detuvo el proceso, se verificó que no había cuentas sin persona ni diferencias de stock, se generó un respaldo y se completó la instalación de procedimientos y permisos.

La base principal ya tiene `usuarios.id_persona` obligatorio. **No volver a ejecutar** `cambios/v5_cuentas_individuales.sql` sobre producción. El tramo que completó la instalación fue:

```sql
source 13_procedimientos_usuarios.sql;
source 07_permisos_plantilla.sql;
```

La regresión v5 se repitió correctamente en `inventario_rrhh_prueba` el 17-nov-2026 con el ejecutor corregido. Confirmó `errores_v5_persona_obligatoria = 0`, 18 tablas, 30 triggers, 4 vistas, 19 procedimientos, stock consistente, idempotencia por UUID y rechazo de suplantación. Los permisos v5 también pasaron: OPERADOR ejecuta el catálogo de turno, pero no puede listar ni actualizar usuarios ni escribir materiales; ADMINISTRACIÓN puede listar y actualizar usuarios mediante procedimientos, pero tampoco puede escribir tablas directamente. La migración se detiene sin modificar tablas si encuentra una cuenta existente sin `id_persona`. No elimina cuentas, movimientos, carnets ni kardex.

## Verificación esperada

```sql
select column_name, is_nullable
from information_schema.columns
where table_schema = database()
  and table_name = 'usuarios'
  and column_name = 'id_persona';

select count(*) as cuentas_sin_persona
from usuarios
where id_persona is null;

select count(*) as procedimientos
from information_schema.routines
where routine_schema = database()
  and routine_type = 'PROCEDURE';
```

Resultado esperado: `id_persona = NO`, cero cuentas sin persona y 19 procedimientos.

