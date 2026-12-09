# Cambios v4.8 — usuarios y autenticación

Esta versión agrega usuarios reales sin copiar el patrón inseguro de los proyectos de referencia. Java genera y verifica hashes BCrypt; MySQL no recibe ni compara contraseñas en texto plano.

## Procedimientos

| Procedimiento | Uso |
|---|---|
| `sp_crear_primer_administrador` | Configuración única. Crea el primer DESARROLLADOR y desactiva `carga_inicial` en la misma transacción. |
| `sp_obtener_credenciales` | Devuelve el hash y los datos mínimos del usuario activo solicitado. |
| `sp_crear_usuario` | Un ENCARGADO o DESARROLLADOR crea una cuenta y su persona de atención ligada. |
| `sp_cambiar_clave` | La pantalla Perfil sustituye el hash BCrypt del usuario autenticado. |
| `sp_cambiar_estado_usuario` | Activa o desactiva una cuenta sin borrarla. Impide desactivar la propia cuenta o dejar el sistema sin administrador activo. |
| `sp_listar_usuarios` | Lista administrativa que nunca devuelve `password_hash`. |

## Reglas

- Los usuarios y hashes BCrypt son obligatorios; el nombre de usuario admite letras, números, punto, guion y guion bajo, de 3 a 25 caracteres.
- `carga_inicial` nunca puede iniciar sesión. El primer administrador la desactiva junto con su ficha de atención.
- Solo los roles de negocio `ENCARGADO` y `DESARROLLADOR` crean cuentas, cambian estados o listan usuarios.
- La aplicación verifica la contraseña localmente con BCrypt antes de conservar la sesión; la base solo recibe hashes ya creados.
- La cuenta técnica compartida de MySQL no identifica a la persona final. Por eso Java debe enviar siempre el ID y persona guardados en sesión; si se necesita una barrera no manipulable por el cliente se requerirá una API de servidor.

## Validación aislada

La regresión recrea una identidad `carga_inicial` exclusivamente en `inventario_rrhh_prueba`, crea `admin_v48`, luego prueba creación, lectura de credenciales, cambio de hash, desactivación y duplicado. Nunca toca `inventario_recursos_humanos_in4av`.

```sql
source pruebas/ejecutar_pruebas_v4_2.sql;
```

La regresión fue ejecutada correctamente el 14-nov-2026: cerró con 18 tablas, 30 triggers, 4 vistas, 14 procedimientos y `v_control_stock` sin diferencias. Los errores de usuario repetido y de segundo administrador inicial fueron los casos negativos esperados; no hubo errores imprevistos.

## Instalación en producción pendiente

Después de que la regresión sea correcta, instalar como administrador:

```sql
use inventario_recursos_humanos_in4av;
source 13_procedimientos_usuarios.sql;
source 07_permisos_plantilla.sql;
```

No se crea todavía un administrador real desde SQL. La pantalla de configuración inicial de Java generará BCrypt localmente y llamará una única vez a `sp_crear_primer_administrador`; nunca se pega una contraseña ni un hash real en Git o en el chat.
