# Prueba aislada de permisos técnicos v4.9 y v5 preparada

Esta prueba no toca `inventario_recursos_humanos_in4av`. Crea dos cuentas temporales de MySQL solo en `localhost`, con clave aleatoria, para validar los permisos sobre `inventario_rrhh_prueba`.

## 1. Preparar las cuentas

Después de ejecutar la regresión v5, sigue conectado como `root` y ejecuta:

```sql
source pruebas/preparar_prueba_permisos_v4_3.sql;
```

MySQL mostrará una contraseña aleatoria para cada cuenta. Anótalas de forma temporal y no las pegues en Git ni en un chat.

Si una clave aparece en una captura, archivo de salida o chat, no la uses: ejecuta primero la limpieza del paso 4 y vuelve a ejecutar este paso para generar cuentas nuevas.

## 2. Probar la cuenta operativa

En otra terminal, desde la carpeta `database`, conéctate como `prueba_operacion_v43` usando `-p` para que MySQL pida su clave:

```powershell
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u prueba_operacion_v43 -p --default-character-set=utf8mb4
```

En `mysql>` ejecuta estas líneas, una por una:

Escribe solo las sentencias SQL: no copies el prefijo `mysql>` ni pegues la salida de la consola de nuevo dentro de MySQL.

```sql
use inventario_rrhh_prueba;
select current_user(), current_role();
select id_material, cantidad_material from materiales limit 3;
call sp_buscar_visitas(curdate() - interval 7 day, curdate(), '');
call sp_listar_inventario_mensual(curdate());
call sp_obtener_credenciales('usuario_que_no_existe');
call sp_listar_personal_turno();
select * from personal_atencion limit 1;
select * from usuarios limit 1;
call sp_listar_usuarios(2, 2);
call sp_crear_personal_atencion(2, 2, 'No debe crear v49', @persona);
call sp_cambiar_clave(2, 2, 10, null);
call sp_actualizar_usuario(2, 2, 2, 'admin_v48', 'DESARROLLADOR');
update materiales set cantidad_material = 0 where id_material = 'CARNET-V42';
```

Resultado esperado: las consultas, `sp_obtener_credenciales(...)` y `sp_listar_personal_turno()` funcionan; `personal_atencion` y `usuarios` dan `ERROR 1142`, mientras que `sp_listar_usuarios(...)`, `sp_crear_personal_atencion(...)`, `sp_cambiar_clave(...)` y `sp_actualizar_usuario(...)` dan `ERROR 1370`. El `UPDATE` tampoco modifica nada.

## 3. Probar la cuenta administrativa

Repite la conexión con `-u prueba_administracion_v43 -p` y ejecuta:

```sql
use inventario_rrhh_prueba;
select current_user(), current_role();
select id_material, cantidad_material from materiales limit 3;
update materiales set cantidad_material = 0 where id_material = 'CARNET-V42';
```

Para v5 agrega estas comprobaciones:

```sql
call sp_listar_personal_turno();
call sp_listar_usuarios(2, 2);
call sp_crear_personal_atencion(2, 2, 'Personal temporal permisos v49', @persona_temporal);
call sp_cambiar_clave(2, 2, 10, null);
call sp_actualizar_usuario(2, 2, 2, 'admin_v48', 'DESARROLLADOR');
```

La cuenta administrativa debe mostrar `rol_prueba_administracion_v43`, ejecutar los procedimientos de catálogo y usuarios, y recibir `ERROR 1644` por el hash nulo. También debe permitir la actualización inocua del propio administrador con el mismo rol y usuario. Debe rechazar el `UPDATE` directo. Esto demuestra que tiene administración mediante procedimientos, sin abrir escritura directa sobre las tablas.

## 4. Eliminar las cuentas temporales

Vuelve a la sesión `root` y ejecuta:

```sql
source pruebas/limpiar_prueba_permisos_v4_3.sql;
```

Después, las contraseñas generadas dejan de servir porque las cuentas ya no existen.

## Resultado validado y pendiente v5

El 11-nov-2026 se verificaron ambas cuentas contra `inventario_rrhh_prueba`: los roles operativo y administrativo pudieron consultar materiales y ejecutar `sp_buscar_visitas`; ambos recibieron `ERROR 1142` al intentar leer `usuarios` o actualizar directamente `materiales`. `CARNET-V42` conservó cantidad `5`.

El 16-nov-2026 se validó v4.9: operación pudo llamar `sp_obtener_credenciales` y `sp_listar_personal_turno`, pero recibió `ERROR 1142` al leer directamente catálogo o usuarios y `ERROR 1370` al intentar administrar catálogo, usuarios o claves. Administración pudo listar usuarios, crear un registro temporal de catálogo y ejecutar `sp_cambiar_clave` hasta su validación BCrypt; ambos roles siguieron sin `UPDATE` directo sobre `materiales`.

El 17-nov-2026 se validó v5 sobre la regresión limpia: OPERADOR recibió `ERROR 1370` al intentar `sp_actualizar_usuario`, `ERROR 1142` al leer `usuarios` o modificar `materiales`; ADMINISTRACIÓN pudo listar y actualizar el usuario de prueba mediante procedimientos, pero recibió `ERROR 1142` al intentar modificar `materiales` directamente.
