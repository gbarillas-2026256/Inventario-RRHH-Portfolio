# Inventario RRHH

Aplicacion de escritorio para el control de inventario y materiales de la
Direccion de Recursos Humanos del Congreso de la Republica de Guatemala.

Incluye visitas y constancias, inventario mensual, usuarios y roles, reportes,
compras, ingresos, devoluciones a proveedor, bitacora, extravios y calendario
de ausencias/vacaciones. La interfaz usa JavaFX y la persistencia MySQL mediante
procedimientos almacenados.

> **Edición pública de portafolio (sanitizada):** este repositorio conserva íntegra la arquitectura (`Java 21`, `JavaFX 21`, `HikariCP`, `BCrypt`, `TLS VERIFY_CA`, `Apache POI`, `25` tablas, `62` SPs, `38` triggers y pruebas). Para proteger la privacidad institucional, `database/06_carga_inicial_bienes.sql` usa `60` bienes ficticios de demostración y se excluyeron documentos internos de red LAN y el historial previo de commits. No se versionan contraseñas reales, hashes de producción, `app.properties` ni `root.cnf`. La cuenta histórica `Tester_TxT` queda deshabilitada en producción.

## Modo de prueba (opcional)

Las migraciones no crean una cuenta demo activa en producción. Para una
demostración local, cree una cuenta desde **Administración → Usuarios** cuyo
nombre de usuario empiece con `Tester` (por ejemplo, `Tester_Demo`). La
contraseña se define en ese momento y no se versiona. También puede
provisionarla con un script externo.

La cuenta activa el modo enmascarado: oculta bienes, reportes, usuarios,
credenciales, materiales, visitas, compras y notificaciones existentes. Los
valores numéricos se muestran como `****` o `Q ****`; las exportaciones están
deshabilitadas. El panel de respaldo local solo permite consultar o cambiar la
frecuencia y no muestra datos de la base.

> La cuenta histórica `Tester_TxT` se deshabilita con
> `database/cambios/v5_12_endurecer_cuenta_demo.sql`; no se debe reactivar.
> En modo TESTER solo se pueden administrar cuentas y personal cuyo nombre
> empiece con `Tester`.

## Estado verificado

- Produccion: MySQL 8.4.13 LTS (servicio `MYSQL84`, puerto 3307), 25 tablas,
  38 triggers, 4 vistas, 4 funciones y 62 procedimientos. MySQL 8.0.46 sigue
  en el puerto 3306 para los otros proyectos.
- T5 (compras, ingresos, devoluciones, bitacora y extravios) aplicado y probado.
- v5.9: eliminacion de materiales en dos pasos. La solicitud crea notificaciones
  con desglose de movimientos; la confirmacion definitiva borra el historial y
  el material. Pantalla independiente `Notificaciones` en el menu Administracion.
- v5.11/v5.12: modo de prueba integral; la cuenta publica historica
  `Tester_TxT` queda deshabilitada y sin hash real. `v5_11` ya no reactiva la
  cuenta ni publica credenciales. Listas vacias, valores `****` / `Q ****`,
  exportaciones bloqueadas y panel de respaldo local como referencia.
- v5.13: la eliminacion logica de usuarios es definitiva para el login y el
  listado; un usuario eliminado no se reactiva, no se actualiza y no puede
  cambiar de clave. En modo TESTER solo se administran cuentas y personal Tester.
- Visitas: varias lineas de materiales y carnets por visita, con seleccion de
  impresora por cada carnet (v4.9, verificado 2026-12-06).
- Compras, ingresos, devoluciones, proveedores y ajustes/desactivacion de
  materiales implementados y probados (v5.4 y 17_procedimientos_ajuste_materiales.sql).
- Regresion SQL: PA00-PA07, PB00-PB03, T5-01-T5-13, V59-00 a V59-15,
  V512-01..02 y V513-01..10 en verde.
- `v_control_stock` sin diferencias en produccion y en la base desechable.
- Java: 83 pruebas unitarias y 3 de integracion.
- App-image y MSI `1.0.2` regenerados el 2026-12-07; pendiente la prueba del
  MSI en un equipo limpio.
- TLS con `VERIFY_CA` y `REQUIRE SSL` para la cuenta tecnica de la app.
- MySQL 8.4.9 probado en un servidor aislado con la regresion completa y un
  dump de produccion; produccion opera en MySQL 8.4.13 LTS desde 2026-12-01.
  Ver `docs/PRUEBA_MYSQL_8_4.md`.

## Requisitos

- Windows 10/11 x64.
- JDK 21 para desarrollo.
- Maven 3.9 o superior.
- MySQL 8.4.13 LTS (produccion actual, puerto 3307). MySQL 8.0.46 permanece en
  el puerto 3306 para los otros proyectos.
- WiX Toolset 3.14 solo para generar el instalador MSI.

La aplicacion instalada con MSI incluye su propio runtime de Java y no necesita
que el equipo destino tenga JDK.

## Inicio rapido en desarrollo

```powershell
git clone https://github.com/gbarillas-2026256/Inventario-RRHH-Portfolio.git
cd Inventario-RRHH-Portfolio
mvn -B test
mvn -B -Pintegration test
mvn -B javafx:run
```

La forma recomendada de iniciar la app empaquetada es el ejecutable
`target\dist\InventarioRRHH\InventarioRRHH.exe` o el instalador MSI; en desarrollo
se usa `mvn -B javafx:run`.

> **Importante:** `mvn package` solo actualiza el JAR, no el ejecutable de
> `target\dist`. Después de cambiar el código hay que ejecutar
> `scripts\empaquetar_windows.ps1` y abrir el `.exe` regenerado. Si se abre un
> `InventarioRRHH.exe` viejo, la app sigue mostrando el comportamiento anterior.

La app lee la configuracion de:

```text
%USERPROFILE%\.inventario-rrhh\app.properties
```

Copia `config.example.properties`, completa los valores reales y configura el
truststore TLS. La guia completa esta en
`docs/INSTALACION_WINDOWS.md`.

## Base de datos

### Base nueva

Desde la carpeta `database`, con el cliente de consola de MySQL:

```text
source 00_ejecutar_todo.sql;
source 07_permisos_plantilla.sql;
```

`00_ejecutar_todo.sql` crea el esquema, los triggers, las vistas, las funciones,
los procedimientos y la identidad inicial. No se debe ejecutar sobre una base
existente.

`07_permisos_plantilla.sql` crea los roles tecnicos y sus grants. No crea
cuentas ni contrasenas de MySQL: esas se provisionan fuera del repositorio.

### Base existente

Aplicar solo las migraciones versionadas que falten, en orden. Para el estado
actual (post-v5.13):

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

`v5_9` reemplaza la eliminacion inmediata por un flujo en dos pasos:

1. `sp_eliminar_material` crea dos notificaciones (ENCARGADO y DESARROLLADOR)
   con el desglose de kardex, visitas, compras, ingresos, mermas, devoluciones
   y carnets. No borra el material ni su historial.
2. `sp_eliminar_historial_material` confirma la eliminacion definitiva: borra
   las lineas hijas y el material, y marca las notificaciones como
   `historial_borrado = true`.

Los triggers de inmutabilidad siguen rechazando `DELETE` fuera del procedimiento
autorizado. Despues de aplicar la migracion, reaplicar
`07_permisos_plantilla.sql` para conceder el procedimiento nuevo a
`rol_inventario_administracion`.

Antes de cualquier migracion en produccion: respaldo completo, prueba en
`inventario_rrhh_prueba` y revision de `v_control_stock`.

## Reglas de negocio que no deben romperse

- `solicitado` es un estado independiente; no equivale a recepcion.
- Todo ingreso exige `id_solicitud_compra`.
- Solo las lineas en `BUEN_ESTADO` mueven stock.
- Se permite recepcion parcial.
- La sobre-recepcion solo se registra como
  `detalle_ingreso.material_adicional = 1`.
- Los documentos de solicitud aceptan JPG/PNG de hasta 2 MB y guardan SHA-256.
- Los IDs de usuario/persona salen de la sesion autenticada, nunca de la UI.
- Las solicitudes las crean ENCARGADO/DESARROLLADOR; los ingresos y devoluciones
  los registran OPERADOR/ENCARGADO/DESARROLLADOR.

## Seguridad

- La cuenta tecnica de la app no tiene `SELECT` directo sobre `usuarios`.
- La app usa `db.sslMode=VERIFY_CA` y un truststore propio con la CA de MySQL.
- `inventario_administracion` tiene `REQUIRE SSL`.
- Los roles tecnicos se definen en `database/07_permisos_plantilla.sql`.
- Las contrasenas se guardan solo en `%USERPROFILE%\.inventario-rrhh\` y en el
  gestor de credenciales del servidor MySQL.
- No agregar `app.properties`, `root.cnf`, `*.p12`, dumps ni logs con datos
  reales al repositorio.

Detalle completo: `docs/SEGURIDAD_Y_PERMISOS.md`.

## Pruebas

```powershell
# Unitarias (no requieren MySQL)
mvn -B test

# Integracion (requiere MySQL y app.properties)
mvn -B -Pintegration test

# Paquete
mvn -B -DskipTests package
```

Regresion SQL: recrea solo `inventario_rrhh_prueba` desde cero y no toca
produccion.

```powershell
powershell -File database\pruebas\preparar_copias_prueba.ps1
cd database
cmd /c '"C:\<ruta-mysql84>\bin\mysql.exe" --defaults-extra-file=C:/Users/<usuario>/.inventario-rrhh/root84.cnf --force --default-character-set=utf8mb4 < pruebas\ejecutar_pruebas_v4_2.sql'
```

`mvn clean` falla si existe `target\dist` porque `jpackage` marca sus
ejecutables como solo lectura. Para pruebas rutinarias use `mvn -B test`; el
script de empaquetado limpia esas carpetas antes de compilar.

Resultado esperado: 25 tablas, 38 triggers, 4 vistas, 4 funciones, 62
procedimientos, T5-01 a T5-13 OK, V59-00 a V59-15 OK, V512-01..02 OK,
V513-01..10 OK, PA/PB OK y cero diferencias de stock.

## Empaquetado para Windows

El script reproducible genera una imagen de aplicacion y, opcionalmente, un
MSI por usuario:

```powershell
# App image (no requiere WiX)
powershell -ExecutionPolicy Bypass -File scripts\empaquetar_windows.ps1

# MSI (requiere WiX 3.14 en PATH o -WixPath apuntando a la carpeta bin)
powershell -ExecutionPolicy Bypass -File scripts\empaquetar_windows.ps1 `
  -Msi -WixPath "C:\Program Files (x86)\WiX Toolset v3.14\bin"
```

Salidas:

- `target\dist\InventarioRRHH\InventarioRRHH.exe`
- `target\dist-msi\InventarioRRHH-1.0.2.msi`

El MSI se instala por usuario, crea accesos directos y no requiere privilegios
de administrador. No incluye la configuracion de base de datos ni credenciales.

Guia detallada: `docs/INSTALACION_WINDOWS.md`.

## MySQL 8.4

La regresion completa y la restauracion de un dump de produccion pasaron en
MySQL 8.4.9 aislado. Produccion opera en MySQL 8.4.13 LTS desde 2026-12-01, en
el puerto 3307. Hay un detalle de herramientas: el dump generado por
`mysqldump` 8.0 incluye un `;` dentro del comentario versionado de algunos
triggers de una sola sentencia y MySQL 8.4 lo rechaza al importar. El detalle,
el workaround probado y la recomendacion de actualizacion estan en
`docs/PRUEBA_MYSQL_8_4.md`.

La base de inventario 8.0 en el puerto 3306 se conserva como rollback congelado.
No apuntar la app alli. Cualquier cambio futuro requiere respaldo, ventana de
mantenimiento y prueba previa sobre una copia.

## Documentacion

- `docs/INSTALACION_WINDOWS.md`: instalacion, TLS, MSI y verificacion.
- `docs/PRUEBA_MYSQL_8_4.md`: compatibilidad y upgrade.
- `docs/SEGURIDAD_Y_PERMISOS.md`: diseno de seguridad y roles.
- `docs/PLAN_APLICACION_INVENTARIO_RRHH.md`: plan funcional original.
