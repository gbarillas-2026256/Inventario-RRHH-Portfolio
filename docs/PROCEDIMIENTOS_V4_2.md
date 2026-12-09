# Procedimientos de operación v4.9 y cambio preparado v5

Para actualizar la base principal ya existente, los procedimientos vigentes se instalaron en este orden:

```sql
use inventario_recursos_humanos_in4av;
source 08_procedimientos_operacion.sql;
source 09_procedimiento_visita_idempotente.sql;
source 10_procedimiento_constancia_carnets.sql;
source 11_procedimiento_inventario_mensual.sql;
source 12_procedimiento_material_inicial.sql;
source 13_procedimientos_usuarios.sql;
source 14_procedimientos_catalogo_personal.sql;
```

| Procedimiento | Uso |
|---|---|
| `sp_registrar_visita` | Confirma encabezado, líneas, emisión de carnet, kardex y stock en una transacción. Recibe todas las líneas como JSON. |
| `sp_registrar_merma` | Registra impresión fallida, daño u otra merma, junto con la salida del kardex. |
| `sp_adjuntar_comprobante` | Guarda una imagen JPEG o PNG ya comprimida del comprobante firmado. |
| `sp_buscar_visitas` | Busca por periodo, ID o nombre y apellidos en las visitas ya registradas. |
| `sp_listar_constancia_carnets` | Devuelve las filas de la constancia mensual para un renglón, sin crear movimientos. |
| `sp_listar_inventario_mensual` | Devuelve por material el saldo inicial, entradas, salidas y saldo final de un mes para RRHH. |
| `sp_crear_material_inicial` | Crea un material y registra su saldo inicial como ajuste de kardex en una transacción. |
| `sp_crear_primer_administrador` | Crea el único administrador inicial y desactiva la identidad técnica de carga. |
| `sp_obtener_credenciales` | Devuelve hash BCrypt y datos mínimos de una cuenta activa para iniciar sesión. |
| `sp_crear_usuario` | En v5, un administrador crea una cuenta individual ligada a una persona. |
| `sp_cambiar_clave` | Restablece un hash BCrypt; solo la cuenta técnica administrativa puede ejecutarlo. |
| `sp_actualizar_usuario` | En v5, corrige usuario y rol sin borrar historial. |
| `sp_cambiar_estado_usuario` | Activa o desactiva un usuario sin borrarlo. |
| `sp_listar_usuarios` | Devuelve la lista administrativa sin hashes. |
| `sp_listar_personal_turno` | Devuelve únicamente responsables activos para turno e impresión. |
| `sp_crear_personal_atencion` | Agrega una responsable al catálogo. |
| `sp_actualizar_personal_atencion` | Corrige un nombre sin borrar su historial. |
| `sp_cambiar_estado_personal_atencion` | Activa o desactiva una responsable del catálogo. |

`sp_registrar_visita` bloquea los materiales por `id_material` antes de modificar stock. Esto evita que dos operaciones simultáneas actualicen un mismo saldo en orden diferente. Si una línea falla, revierte la visita completa.

## Ejemplo de visita con carnet liviano

El material de carnets debe existir y tener `es_carnet = 1`. Cada línea de ese material se entrega de una en una y lleva su código impreso:

```sql
set @lineas = json_array(
  json_object(
    'id_material', 'CARNET-BLANCO',
    'tipo_movimiento', 'ENTREGA',
    'cantidad', 1,
    'codigo_carnet', 'CODIGO-IMPRESO-001',
    'id_persona_impresion', 7
  )
);

call sp_registrar_visita_idempotente(
  '0d5f8ec1-20b7-4e26-9d0a-cdaee9d466a4',
  1, 1, '11012', '011', 'Ana', null, 'Lopez', null,
  'Direccion de Recursos Humanos', null, @lineas, @id_visita
);
select @id_visita;
```

La aplicación no arma `INSERT`, `UPDATE` ni el kardex por su cuenta. Solo llama estos procedimientos con `CallableStatement` y muestra los mensajes de error de MySQL.

## Visita sin doble envío (v4.3)

Para la aplicación nueva se usa `sp_registrar_visita_idempotente` de `database/09_procedimiento_visita_idempotente.sql`, no el procedimiento anterior. Recibe primero un UUID generado al abrir la pantalla. Una segunda llamada con ese mismo UUID devuelve la primera visita y no vuelve a descontar el material. El botón Confirmar se deshabilita mientras la llamada está en curso, pero la protección real es el UUID único en MySQL.

## Permisos

Después de crear los procedimientos, ejecuta `07_permisos_plantilla.sql` como administrador, con una contraseña real. El usuario de la aplicación queda sin permiso de cambiar `cantidad_material` directamente; el stock solo cambia dentro de los procedimientos.

## Constancia mensual de carnets (v4.5)

La aplicación pide el mes y renglón, llama al procedimiento y genera el Excel con las columnas de la plantilla: `No.`, `ID`, `APELLIDO 1`, `APELLIDO 2`, `NOMBRES` y `TARJETA`. MySQL no guarda colores ni archivos Excel: el mes se obtiene de `carnet_emitido.fecha_emision`.

```sql
call sp_listar_constancia_carnets('2026-11-01', '011');
```

Un carnet aparece una sola vez porque `carnet_emitido.codigo_carnet` es único. Las mermas, devoluciones y carnets de otro renglón no aparecen.

## Inventario mensual de materiales (v4.6)

La aplicación pide una fecha del mes a consultar y llama al procedimiento. El resultado corresponde a la única bodega RRHH y contiene `No.`, `Código`, `Material`, `Saldo inicial`, `Entradas`, `Salidas` y `Saldo final`. Las entradas y salidas se calculan por el signo de cada movimiento de kardex, por lo que los ajustes positivos y negativos quedan incluidos correctamente.

```sql
call sp_listar_inventario_mensual('2026-11-01');
```

El procedimiento es solo de lectura: no crea un reporte emitido ni modifica stock. La aplicación será responsable de pedir la ubicación donde guardar el Excel; el alta del reporte emitido se implementará en el módulo formal de reportes.

## Alta inicial de material (v4.7)

Solo `ENCARGADO` y `DESARROLLADOR` pueden ejecutar esta operación. El motivo queda guardado en kardex; el precio puede ser `NULL` mientras esté pendiente.

```sql
call sp_crear_material_inicial(
    1, 1, 'CODIGO-MATERIAL', 'Nombre del material',
    5, false, null, 'Carga inicial física'
);
```

## Usuarios y login (v4.8)

El login llama `sp_obtener_credenciales(usuario)` y Java usa BCrypt para verificar la contraseña contra `password_hash`. Ningún procedimiento acepta la contraseña en texto plano.

Desde v4.9, BCrypt debe tener costo 12 o mayor. v5 elimina la cuenta `OPERADOR` compartida: toda cuenta queda ligada a una persona y los procedimientos rechazan que una visita use otra persona como quien atendió. `sp_cambiar_clave` queda exclusivamente para el rol técnico administrativo.

## Catálogo de responsables (v4.9)

`personal_atencion` conserva las personas reales que atienden e imprimen, ligada a cuentas empresariales individuales. OPERADOR llama `sp_listar_personal_turno()` para elegir impresora; ENCARGADO y DESARROLLADOR administran el catálogo mediante los tres procedimientos `sp_*_personal_atencion`.

Para una visita, `p_id_persona` representa a quien atendió. Cada objeto JSON que emite un carné debe incluir `id_persona_impresion` activo; puede ser diferente de quien atendió.

La primera cuenta real se crea una sola vez desde el asistente de configuración inicial de la aplicación mediante `sp_crear_primer_administrador`; esto desactiva `carga_inicial`. El resto de cuentas se crean con `sp_crear_usuario` desde Usuarios, por un ENCARGADO o DESARROLLADOR.

## Prueba de los procedimientos

La regresión completa se centraliza en el ejecutor v5:

```sql
source pruebas/ejecutar_pruebas_v4_2.sql;
```

La salida contiene errores esperados de casos negativos. Tras v5 debe cerrar con 18 tablas, 30 triggers, 4 vistas, 19 procedimientos, `v_control_stock` vacío y cero visitas creadas por el caso fallido.
