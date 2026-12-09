# Instalacion y despliegue en Windows

Esta guia cubre una base nueva, una base existente, la cuenta tecnica de MySQL,
TLS, la configuracion local y el instalador MSI. No sustituye
`docs/SEGURIDAD_Y_PERMISOS.md`; lo complementa con los pasos de instalacion.

## 1. Requisitos

| Componente | Uso | Version probada |
|---|---|---|
| Windows | Equipo cliente | Windows 10/11 x64 |
| MySQL Community | Base de datos | 8.4.13 LTS en inventario (3307); 8.0.46 en 3306 para otros proyectos |
| JDK | Compilar y ejecutar en desarrollo | 21 |
| Maven | Compilar y probar | 3.9+ |
| WiX Toolset | Generar MSI | 3.14.1 |

La aplicacion instalada con MSI incluye su propio runtime Java. El equipo
destino no necesita JDK ni Maven.

## 2. Base nueva

Copiar el repositorio y entrar a la carpeta `database`. Usar el cliente de
consola de MySQL, no Workbench, porque `00_ejecutar_todo.sql` usa `source`.

```powershell
cd C:\ruta\Inventario-RRHH-GB\database
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" `
  --defaults-extra-file=C:/Users/<usuario>/.inventario-rrhh/root.cnf `
  --default-character-set=utf8mb4
```

Dentro del cliente:

```text
source 00_ejecutar_todo.sql;
source 07_permisos_plantilla.sql;
```

`00_ejecutar_todo.sql` crea la base
`inventario_recursos_humanos_in4av`, el esquema, los triggers, las vistas, las
funciones, los procedimientos y la identidad `carga_inicial`. No tiene `DROP`:
no se debe ejecutar sobre una base existente.

`07_permisos_plantilla.sql` crea los roles `rol_inventario_operacion` y
`rol_inventario_administracion`, y concede los procedimientos. No crea cuentas
de MySQL ni contrasenas.

El primer administrador de negocio se completa desde la aplicacion; no se crea
con un `INSERT` manual.

## 3. Base existente

Aplicar solo las migraciones versionadas que falten, en orden, y despues
reaplicar los permisos. Para el estado actual (post-v5.13):

```text
source cambios/v5_9_eliminar_historial_material.sql;
source cambios/v5_10_eliminar_usuario.sql;
source cambios/v5_11_usuario_tester.sql;
source cambios/v5_12_endurecer_cuenta_demo.sql;
source cambios/v5_13_endurecer_usuarios_eliminados.sql;
source 07_permisos_plantilla.sql;
```

`v5_10` agrega `usuarios.eliminado` y la eliminacion logica. `v5_11` y `v5_12`
crean/deshabilitan la cuenta historica de prueba sin publicar un hash real.
`v5_13` recrea los procedimientos de usuarios para que un eliminado no pueda
iniciar sesion, aparecer en el listado, reactivarse o cambiar de clave.
Reaplicar `07_permisos_plantilla.sql` es obligatorio despues de `v5_13` porque
los procedimientos recreados pierden sus permisos `EXECUTE`.

Antes de tocar produccion:

1. Respaldo completo con `mysqldump`.
2. Prueba en `inventario_rrhh_prueba`.
3. Revision de `v_control_stock` y de los conteos.
4. Ventana de mantenimiento.

Si se recrea un procedimiento, hay que volver a conceder su `EXECUTE`; por eso
`07_permisos_plantilla.sql` se reaplica despues de las migraciones.

## 4. Cuentas tecnicas de MySQL

Crear las cuentas fuera del repositorio, con contrasenas distintas y fuertes.
Para desarrollo local se puede usar `localhost`; para la LAN, el host o rango
concreto. No usar `%` sin revision.

```sql
CREATE USER 'inventario_operacion'@'localhost'
  IDENTIFIED BY 'CAMBIAR_CLAVE_OPERACION' REQUIRE SSL;
GRANT 'rol_inventario_operacion' TO 'inventario_operacion'@'localhost';
SET DEFAULT ROLE ALL TO 'inventario_operacion'@'localhost';

CREATE USER 'inventario_administracion'@'localhost'
  IDENTIFIED BY 'CAMBIAR_CLAVE_ADMINISTRACION' REQUIRE SSL;
GRANT 'rol_inventario_administracion' TO 'inventario_administracion'@'localhost';
SET DEFAULT ROLE ALL TO 'inventario_administracion'@'localhost';
```

`rol_inventario_administracion` hereda `rol_inventario_operacion`. La cuenta
administrativa no recibe `SELECT` directo sobre `usuarios`; solo ejecuta los
procedimientos autorizados.

Comprobar que el rol quedo activo:

```sql
SELECT CURRENT_ROLE();
SHOW GRANTS FOR 'inventario_administracion'@'localhost';
```

## 5. TLS y truststore

La app usa `db.sslMode=VERIFY_CA`. Necesita confiar en la CA del servidor MySQL.
Se usa un truststore propio para no modificar el `cacerts` del JDK ni el runtime
empaquetado.

1. Copiar **solo** el certificado publico de la CA desde el servidor. Nunca
   copiar `ca-key.pem` ni `server-key.pem`.

```powershell
Copy-Item "C:\ProgramData\MySQL\MySQL Server 8.4\Data\ca.pem" `
  "$HOME\Desktop\ca.pem"
```

2. Crear el truststore en el perfil del usuario:

```powershell
New-Item -ItemType Directory -Force "$HOME\.inventario-rrhh" | Out-Null
& "C:\Program Files\Java\jdk-21\bin\keytool.exe" `
  -importcert -alias mysql-inventario-rrhh `
  -file "$HOME\Desktop\ca.pem" `
  -keystore "$HOME\.inventario-rrhh\truststore.p12" `
  -storetype PKCS12 -storepass changeit -noprompt
```

3. Verificar la entrada:

```powershell
& "C:\Program Files\Java\jdk-21\bin\keytool.exe" `
  -list -keystore "$HOME\.inventario-rrhh\truststore.p12" `
  -storepass changeit
```

4. Copiar `truststore.p12` a cada PC y referenciarlo en `app.properties`.

Si MySQL se reinstala y genera una CA nueva, hay que recrear y redistribuir el
truststore.

### 5.1 Equipos cliente en red (multi-PC)

> **Actualizacion 2026-12-01:** el servidor de inventario es MySQL 8.4.13 LTS en
> el puerto **3307** (servicio `MYSQL84`). El puerto 3306 queda para MySQL 8.0.46
> y los otros proyectos; no apuntar la app de inventario a 3306.
>
> - Servidor actual: `<IP_SERVIDOR_INTERNO>` (Wi-Fi, perfil Publico). Reservar esa IP en
>   el router (DHCP reservation) o usar un hostname fijo antes de instalar las 6 PCs.
> - Firewall del servidor: regla `MySQL 8.4 Inventario RRHH (TCP 3307)`, solo
>   `<SUBRED_LAN>`. Si la red de oficina usa otro rango, ajustar la regla y la
>   cuenta MySQL.
> - Cuenta: `inventario_administracion` tiene entradas `@localhost` y
>   `@<SUBRED_LAN>.%`, con `caching_sha2_password`, `REQUIRE SSL` y los mismos grants.
>   La clave se entrega por el canal institucional; no se guarda en Git.
> - TLS: el 8.4 reutiliza el `ca.pem`, `server-cert.pem` y `server-key.pem` del
>   8.0. El `truststore.p12` actual, creado desde el `ca.pem` del 8.0, sigue
>   sirviendo. En cada PC nueva copiar solo el `ca.pem` publico y crear su propio
>   truststore.
>
> Ejemplo de configuracion en cada PC cliente:
>
> ```properties
> db.host=<IP_SERVIDOR_INTERNO>
> db.port=3307
> db.name=inventario_recursos_humanos_in4av
> db.user=inventario_administracion
> db.password=CAMBIAR_CLAVE_REAL
> db.sslMode=VERIFY_CA
> db.trustStore=C:/USUARIO/.inventario-rrhh/truststore.p12
> db.trustStorePassword=changeit
> ```
>
> La app de esta PC servidor usa `db.host=localhost` y `db.port=3307`.
> La prueba MSI en un equipo limpio y la configuracion de las 6 PCs siguen
> pendientes. No cambiar los clientes a 3306: esa base es el rollback congelado
> del inventario.

Cada PC que use la app contra el MySQL central necesita su propia configuracion;
no se copia la carpeta `.inventario-rrhh` completa de otra PC.

1. En `app.properties`, `db.host` debe ser el host o la IP del servidor MySQL en
   la LAN, no `localhost` (salvo que la app y MySQL esten en la misma PC).
2. Copiar solo el `ca.pem` publico del servidor y crear el `truststore.p12` en
   el perfil del usuario de cada PC, con los pasos 1 a 3 de esta seccion.
3. Mantener `db.sslMode=VERIFY_CA` y `db.trustStore` apuntando al truststore
   de esa PC. `VERIFY_IDENTITY` solo funciona si el certificado del servidor
   incluye en CN/SAN el nombre o la IP usados en `db.host`; el certificado
   autogenerado de MySQL no lo cumple, por eso la configuracion probada usa
   `VERIFY_CA`.
4. La cuenta MySQL de la app debe tener `REQUIRE SSL` (seccion 4). Comprobar
   desde cada PC con el cliente MySQL, usando una copia local del `ca.pem`:

   ```powershell
   & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" `
     --ssl-mode=VERIFY_CA --ssl-ca="$HOME\Desktop\ca.pem" `
     -h SERVIDOR -u inventario_administracion -p `
     -e "SHOW STATUS LIKE 'Ssl_version'; SHOW STATUS LIKE 'Ssl_cipher';"
   ```

   Debe responder `TLSv1.3` (o `TLSv1.2`) y un cifrado. Si la cuenta no exige
   SSL, corregirla en el servidor con
   `ALTER USER 'inventario_administracion'@'<host>' REQUIRE SSL;`.
5. No usar `db.sslMode=DISABLED` ni `PREFERRED` en produccion. La politica es
   TLS verificado con `VERIFY_CA`.

## 6. Configuracion local de la app

Crear `%USERPROFILE%\.inventario-rrhh\app.properties` a partir de
`config.example.properties`. Ejemplo:

```properties
# En la PC servidor: db.host=localhost. En las demas PCs: IP del servidor.
db.host=<IP_SERVIDOR_INTERNO>
db.port=3307
db.name=inventario_recursos_humanos_in4av
db.user=inventario_administracion
db.password=CAMBIAR_CLAVE_REAL
db.sslMode=VERIFY_CA
db.connectTimeout=5000
db.socketTimeout=30000
db.trustStore=C:/USUARIO/.inventario-rrhh/truststore.p12
db.trustStorePassword=changeit
```

Usar `/` en las rutas de `.properties`; la barra invertida es un caracter de
escape. No guardar este archivo en Git, ZIP, correo ni documentacion.

## 7. Ejecutar desde el codigo

```powershell
cd C:\ruta\Inventario-RRHH-GB
mvn -B test
mvn -B -Pintegration test
mvn -B javafx:run
```

No existe un lanzador batch; el ejecutable de escritorio es
`target\dist\InventarioRRHH\InventarioRRHH.exe` o el MSI. Si necesita un build
desde cero, use `mvn -B clean test` solo cuando no exista `target\dist`; `jpackage`
marca sus ejecutables como solo lectura y `mvn clean` no puede borrarlos.

## 8. Generar el instalador MSI

Requisitos: JDK 21 con `jpackage`, Maven en `PATH` y WiX 3.14. El script no
descarga WiX.

```powershell
powershell -ExecutionPolicy Bypass -File scripts\empaquetar_windows.ps1 `
  -Msi -WixPath C:\ruta\wix314
```

Si WiX esta en `PATH`, se puede omitir `-WixPath`. Para generar solo la imagen
de aplicacion:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\empaquetar_windows.ps1
```

Salidas:

- `target\dist\InventarioRRHH\InventarioRRHH.exe`
- `target\dist-msi\InventarioRRHH-1.0.2.msi`

El MSI es por usuario, crea accesos directos y no requiere administrador. No
incluye `app.properties`, `truststore.p12` ni datos de base.

Nota: `jpackage` marca el `.exe` generado como solo lectura. El script limpia
esas carpetas antes de `mvn clean`; si se borra manualmente, quitar el atributo
de solo lectura.

## 9. Instalar, actualizar y desinstalar

Instalacion normal: doble clic en el MSI. Instalacion silenciosa:

```powershell
msiexec /i target\dist-msi\InventarioRRHH-1.0.2.msi /qn /norestart
```

El programa queda en `%LOCALAPPDATA%\InventarioRRHH`. La configuracion sigue en
`%USERPROFILE%\.inventario-rrhh`, por lo que una actualizacion no la borra.

Para una version nueva, generar el MSI con otra `-Version` y el mismo
`--win-upgrade-uuid` del script; instalar encima. Antes de actualizar la app,
respaldar la base y aplicar las migraciones SQL que correspondan.

Desinstalar:

```powershell
msiexec /x target\dist-msi\InventarioRRHH-1.0.2.msi /qn /norestart
```

La desinstalacion no borra `%USERPROFILE%\.inventario-rrhh` ni la base de datos.

## 10. Verificacion despues de instalar

1. La app abre y permite iniciar sesion.
2. La conexion usa TLS 1.3 y `VERIFY_CA` (no desactivar TLS para probar).
   Comprobar con `SHOW STATUS LIKE 'Ssl_version';` y
   `SHOW STATUS LIKE 'Ssl_cipher';`; en el servidor, la cuenta de la app debe
   tener `ssl_type=ANY` (`REQUIRE SSL`). Si se usa `VERIFY_IDENTITY`, el
   certificado del servidor debe incluir el host en CN/SAN.
3. `fn_administrador_activo_id()` devuelve un id mayor que cero.
4. Los listados de T5 responden: proveedores, solicitudes, ingresos,
   devoluciones, bitacora y extravios.
5. `v_control_stock` no tiene diferencias.
6. La regresion SQL completa termina con 24/38/4/3/56 y T5/PA/PB en verde.
7. Probar instalacion, arranque y desinstalacion del MSI en un equipo limpio
   del departamento antes del despliegue final.

## 11. Problemas comunes

| Sintoma | Causa probable | Accion |
|---|---|---|
| `mvn clean` no borra `target\dist\...\InventarioRRHH.exe` | jpackage lo marco como solo lectura | Usar el script o quitar el atributo de solo lectura |
| `WiX 3.x no encontrado` | `candle.exe`/`light.exe` no estan en PATH | Instalar WiX 3.14 o pasar `-WixPath` |
| `No se pudo encontrar ... app.properties` | Falta la configuracion local | Crear `%USERPROFILE%\.inventario-rrhh\app.properties` |
| Error TLS `VERIFY_CA` | Truststore ausente o CA distinta | Recrear `truststore.p12` con el `ca.pem` correcto |
| Error TLS `VERIFY_IDENTITY` | El certificado del servidor no incluye el host en CN/SAN | Usar `VERIFY_CA` o reemitir el certificado con el SAN correcto |
| `Access denied` al llamar procedimientos | Rol no concedido o default role no activo | Revisar `GRANT` y `SET DEFAULT ROLE` |
| `FUNCTION ... does not exist` | Base existente sin v5_7 | Aplicar `cambios/v5_7_fn_administrador_activo_id.sql` y reaplicar 07 |
| La app no ve la base en otra PC | Host de cuenta MySQL o firewall | Crear la cuenta para el host correcto y abrir solo el puerto necesario |

## 12. Seguridad operativa

- No versionar `app.properties`, `root.cnf`, `truststore.p12`, dumps, logs con
  datos reales ni archivos de contrasenas.
- La cuenta de la app no debe tener `SELECT` directo sobre `usuarios`.
- No usar la cuenta `root` para la aplicacion.
- Rotar credenciales cuando haya sospecha de exposicion y eliminar respaldos
  antiguos que contengan claves ya invalidadas.
- Mantener el repositorio privado y revisar los permisos de las cuentas MySQL
  antes de cada instalacion.
