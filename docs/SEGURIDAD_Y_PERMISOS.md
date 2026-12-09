# Seguridad y permisos

## Dos capas que se complementan

La aplicacion tendra los roles de negocio `OPERADOR`, `ENCARGADO` y `DESARROLLADOR`. Ese patron se toma de la aplicacion Cine: la sesion determina que pantallas y acciones muestra la interfaz.

MySQL aplica una segunda barrera tecnica con los roles `rol_inventario_operacion` y `rol_inventario_administracion`, definidos en `database/07_permisos_plantilla.sql`. No representan personas ni sustituyen los roles de negocio:

| Capa | Decide | Ejemplo |
|---|---|---|
| Aplicacion | Que puede hacer la persona autenticada | Un OPERADOR registra una visita; un ENCARGADO puede corregir un catalogo. |
| MySQL | Que puede hacer una credencial tecnica | La cuenta operativa llama procedimientos, pero no modifica tablas ni lee hashes o firmas. |

El patron de Cine se reutiliza para la primera capa, no como seguridad unica. Ocultar un boton no evita que alguien use una credencial MySQL desde otro cliente.

## Cuentas tecnicas

No hace falta crear una cuenta MySQL por cada operadora. Se usaran dos cuentas tecnicas distintas al instalar:

| Cuenta | Rol MySQL | Uso |
|---|---|---|
| `inventario_operacion` | `rol_inventario_operacion` | Visitas, carnets, mermas, comprobantes y busquedas. |
| `inventario_administracion` | `rol_inventario_administracion` | Funciones administrativas cuando existan sus procedimientos. |

Las contrasenas se crean directamente por el administrador de MySQL y no se guardan en scripts, Java, Git ni archivos ZIP. Durante desarrollo se pueden limitar a `localhost`; para la LAN se concede acceso solo al rango o equipos aprobados.

Una cuenta MySQL no identifica por sí misma a Angie, Mariela u otra persona: identifica a la aplicación. Desde v5, cada trabajadora tendrá una cuenta empresarial individual; JavaFX conserva su sesión autenticada y usa automáticamente su `id_persona` como responsable de cada movimiento. Cada carné persiste además `id_persona_impresion`, que puede ser otra persona activa. La cuenta técnica compartida no sustituye la identidad de negocio registrada en la visita.

La configuración operativa y administrativa no debe vivir junta en todas las PCs. La PC autorizada para ENCARGADO/DESARROLLADOR puede tener la cuenta técnica administrativa; las PCs de operación solo la cuenta técnica operativa. Si MySQL se expone fuera de la LAN interna, se debe usar una API o VPN antes de distribuir la aplicación.

## Reglas no negociables

1. La aplicacion no recibe `INSERT`, `UPDATE` ni `DELETE` directo sobre tablas de negocio.
2. `usuarios.password_hash`, `visita_documento.imagen`, visitas y kardex no reciben `SELECT` global. Cada pantalla obtiene solo lo necesario mediante una vista o procedimiento.
3. Antes de distribuir la aplicación, se revisa el definidor de procedimientos y se usa una cuenta de despliegue dedicada si la política del servidor lo requiere; la app nunca usa `root`.
4. El login recupera el hash por nombre de usuario mediante `sp_obtener_credenciales`; Java verifica BCrypt con costo 12 o mayor y nunca envía la contraseña a un procedimiento para compararla.
5. Cada permiso nuevo se prueba iniciando sesion con la cuenta tecnica correspondiente: debe poder hacer su caso de uso y fallar al intentar leer o escribir lo prohibido.

## Estado comprobado al 16-nov-2026 y cambio preparado v5

- `sp_obtener_credenciales`, usuarios, catálogo de turno y las restricciones de carné están instalados.
- BCrypt de costo menor que 12 es rechazado por la base.
- Operación puede obtener credenciales y catálogo activo mediante procedimientos, pero no leer `usuarios` ni `personal_atencion` directamente, administrar cuentas, cambiar claves ni escribir tablas.
- Administración puede ejecutar procedimientos de usuarios y catálogo, pero tampoco recibe DML directo.
- Cada procedimiento futuro se concede y prueba de forma explícita antes de instalarse en producción.

La comprobación aislada está documentada en `docs/PRUEBA_PERMISOS_V4_3.md`. Se validó hasta v4.9 el 16-nov-2026 con dos cuentas locales temporales; la revocación final en producción confirmó que OPERADOR no conserva `SELECT` directo sobre el catálogo. v5 todavía debe ejecutar regresión y prueba de permisos antes de instalarse en producción.

## Conexión segura y truststore TLS (Java + MySQL)

Desde la fase T2, `Db.java` arma la conexión con `Properties` explícitas sin `autoReconnect=true` y con parámetros acotados de red y cifrado:

- `connectTimeout=5000` (5 segundos máximo para establecer conexión TCP).
- `socketTimeout=30000` (30 segundos máximo de espera por consulta/SP).
- `noAccessToProcedureBodies=true` (evita consultar `mysql.proc` con usuarios técnicos sin privilegios globales).
- `sslMode=VERIFY_CA` por defecto (configurable opcionalmente vía `db.sslMode` en `app.properties`).

### Truststore propio de la aplicación (CA de MySQL)

Con `sslMode=VERIFY_CA` (o `VERIFY_IDENTITY`) la aplicación debe confiar en la CA del servidor MySQL. Se usa un **truststore propio** (`truststore.p12`) en lugar de modificar el `cacerts` del JDK: no pide administrador en cada PC, no se pierde al actualizar Java y funciona también con un runtime empaquetado con `jpackage`. Contiene solo certificados públicos.

1. **Una sola vez, en el servidor MySQL**, abre PowerShell **como administrador** (la carpeta `Data` está protegida) y copia solo el certificado de la CA. Nunca copies `ca-key.pem` ni `server-key.pem`:

```powershell
Copy-Item "C:\ProgramData\MySQL\MySQL Server 8.0\Data\ca.pem" "$HOME\Desktop\ca.pem"
```

2. Crea el truststore (no requiere administrador; ajusta la ruta del JDK si difiere):

```powershell
New-Item -ItemType Directory -Force "$HOME\.inventario-rrhh" | Out-Null
& "C:\Program Files\Java\jdk-21\bin\keytool.exe" -importcert -alias mysql-inventario-rrhh -file "$HOME\Desktop\ca.pem" -keystore "$HOME\.inventario-rrhh\truststore.p12" -storetype PKCS12 -storepass changeit -noprompt
```

3. Verifica que contiene una entrada `trustedCertEntry`:

```powershell
& "C:\Program Files\Java\jdk-21\bin\keytool.exe" -list -keystore "$HOME\.inventario-rrhh\truststore.p12" -storepass changeit
```

4. En `%USERPROFILE%\.inventario-rrhh\app.properties` agrega (con `/`, porque en `.properties` la `\` es de escape):

```
db.trustStore=C:/Users/<usuario>/.inventario-rrhh/truststore.p12
```

   `db.trustStorePassword` es opcional (`changeit` por defecto). No es un secreto: el archivo solo guarda certificados públicos, pero Java exige una clave.
5. Para las demás PCs, copia ese mismo `truststore.p12` a su `%USERPROFILE%\.inventario-rrhh\` y repite el paso 4. Si MySQL se reinstala y genera una CA nueva, hay que recrear y redistribuir el truststore.
6. Si `db.trustStore` no está definido, Java usa el `cacerts` del JDK (comportamiento anterior). Si está definido y el archivo no existe, la app se detiene con un mensaje claro.
7. En desarrollo local, `db.sslMode=REQUIRED` mantiene el cifrado pero no verifica la CA. **En producción multi-PC debe usarse `VERIFY_CA` (o `VERIFY_IDENTITY`).**

## Política de contraseñas y cambio de clave

- La longitud mínima obligatoria para nuevas cuentas y cambios de clave es de **12 caracteres** (y máximo 72 bytes UTF-8 por límite de BCrypt), validada en `UserService`.
- `sp_cambiar_clave` exige `p_id_usuario_admin` y `p_id_persona_admin` activos con rol `ENCARGADO` o `DESARROLLADOR`.
- Los scripts SQL conceden permisos exclusivamente a los roles técnicos (`rol_inventario_operacion` y `rol_inventario_administracion`), sin referencias fijas a `'inventario_administracion'@'localhost'`.

## Doble envio de una visita

La interfaz deshabilitara **Confirmar** cuando inicia el envio. Esa medida no basta ante doble clic, perdida de red o reintento automatico.

La solucion propuesta para `sp_registrar_visita` es que Java genere una vez `UUID.randomUUID()` al abrir la visita y lo envie como `uuid_operacion`. La tabla `visitas` tendra un indice `UNIQUE` para ese valor. Si llega el mismo UUID otra vez, el procedimiento devuelve la visita original sin crear otra salida de stock. Un UUID distinto representa una nueva visita.

La mejora v4.3 se validó en la base desechable y sigue vigente. Los permisos técnicos se volvieron a probar en v4.9 con cuentas MySQL temporales y la base principal se respaldó antes de cada cambio estructural. Cada procedimiento nuevo se agrega explícitamente al rol técnico correcto y se prueba antes de instalarlo en producción.
