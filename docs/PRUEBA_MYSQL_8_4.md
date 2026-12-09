# Prueba de compatibilidad con MySQL 8.4

## Corte de produccion 2026-12-01 (MySQL 8.4.13 LTS)

**Estado:** la base de inventario ya opera en MySQL 8.4.13 LTS, puerto **3307**,
servicio Windows `MYSQL84` con inicio automatico. MySQL 8.0.46 sigue en el puerto
3306 para los otros proyectos; esas bases no se tocaron.

- Respaldo pre-corte: `C:\Users\<usuario>\Backups\inventario_prod_final_20261201_205324.sql`
  (2,683,741 bytes). Workaround de 4 triggers; dump fijo de 2,683,737 bytes.
- Respaldo post-corte: `C:\Users\<usuario>\Backups\inventario_prod_84_postcutover_20261201_211352.sql`
  (2,683,737 bytes, SHA-256 `2A9975AADDDAB3A3DAE3E061145C3F45B0B92D43704117548A3EB71657031F85`).
- Importacion 8.4: 24 tablas, 38 triggers, 4 vistas, 3 funciones, 56 procedimientos.
- Datos clave: 0 inconsistencias de stock, 5/5 documentos con hash y tamano OK,
  `admin_id=2`, 2 materiales, 5 documentos.
- Cuenta de app: `inventario_administracion@localhost` y `@<SUBRED_LAN>.%` con
  `caching_sha2_password` y `REQUIRE SSL`; 13 rutinas visibles; conexion local y
  LAN con `VERIFY_CA`.
- Regresion SQL 8.4: 0 `FALLO`; 24/38/4/3/56; `visitas_creadas_por_error=0`.
  Evidencia: `C:\Users\<usuario>\Backups\mysql84_prod_regresion_20261201.log`.
- Java: 34/34 unitarias y 3/3 integracion con `VERIFY_CA` y el truststore de
  produccion. La app de esta PC usa `localhost:3307`.
- Las 6 PCs de la oficina usaran `<IP_SERVIDOR_INTERNO>:3307`; falta la prueba MSI en un
  equipo limpio y la configuracion/truststore de cada PC. Ver
  `docs/INSTALACION_WINDOWS.md`.
- Rollback: la base de inventario 8.0 sigue intacta en 3306. Si no hay escrituras
  nuevas en 8.4, basta volver `db.port=3306`. Si ya hay escrituras, hace falta
  una reversa dump/restore; no se debe asumir que 8.0 tiene los datos nuevos.

## Prueba historica con MySQL 8.4.9 (2026-12-01, aislada)

**Fecha:** 2026-12-01
**Copia de prueba:** MySQL 8.4.9 portable, aislada en `127.0.0.1:3307`, con
datadir temporal.

No se instalo MySQL 8.4 sobre el servidor 8.0. No se cambio el servicio de
produccion, sus datos ni sus credenciales.

## 1. Regresion SQL completa

Se ejecuto el mismo runner de regresion del repositorio sobre el servidor 8.4
aislado:

```bat
cd C:\Users\<usuario>\Desktop\inventario-rrhh\database
"C:\...\mysql84\bin\mysql.exe" --protocol=TCP --host=127.0.0.1 --port=3307 ^
  --user=root --ssl-mode=DISABLED --force --default-character-set=utf8mb4 ^
  < pruebas\ejecutar_pruebas_v4_2.sql
```

Resultado real:

- Salida del cliente: `0`.
- `T5-01` a `T5-13`: `OK`.
- `PA00` a `PA07`: `OK`.
- `PB00` a `PB03`: `OK`.
- Conteos finales: `24` tablas, `38` triggers, `4` vistas, `3` funciones,
  `56` procedimientos.
- `v_control_stock`: `0` diferencias.
- Visitas creadas por error: `0`.

Los mensajes `ERROR 1644`, `ERROR 3819`, `ERROR 1062` y similares de la salida
son los casos negativos esperados de la regresion; no hubo `FALLO`.

## 2. Restauracion de un dump de produccion

Se genero un dump de la base real con el cliente 8.0.46:

```powershell
mysqldump --defaults-extra-file=C:/Users/<usuario>/.inventario-rrhh/root.cnf `
  --single-transaction --routines --triggers --events `
  --set-gtid-purged=OFF --no-tablespaces `
  --databases inventario_recursos_humanos_in4av `
  > mysql84_prod_dump.sql
```

### Hallazgo: triggers de una sola sentencia

La primera importacion fallo en la definicion del trigger
`trg_carnet_emitido_bu`:

```text
ERROR 1064 (42000) at line 221: You have an error in your SQL syntax;
... near ' */' at line 1
```

La linea problemática tiene esta forma:

```sql
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER ...
FOR EACH ROW signal sqlstate '45000' set message_text = '...'; */;;
```

El `;` del cuerpo del trigger queda dentro del comentario versionado. Ese
formato lo genera `mysqldump` 8.0; MySQL 8.4 lo rechaza al importar. No es un
problema del esquema de la aplicacion: los triggers creados desde los scripts
del proyecto si funcionan en 8.4 (la regresion del punto 1 los creo todos).

### Workaround probado

Mover el `;` fuera del comentario, solo en las lineas de trigger que terminan
con `; */;;`:

```text
... set message_text = '...' */;;
```

La transformacion se hizo preservando bytes con codificacion Latin-1, porque el
dump contiene imagenes binarias en `visita_documento`. No se debe hacer con una
lectura/escritura UTF-8 normal: los bytes invalidos se reemplazan y el archivo
crece/corrompe. Cambiaron 8 bytes en total, correspondientes a los triggers de
una sola sentencia.

### Resultado despues del workaround

- Importacion: salida `0`.
- Conteos: `24` tablas, `38` triggers, `4` vistas, `3` funciones,
  `56` procedimientos.
- `mysqlcheck --check --databases inventario_recursos_humanos_in4av`: todas las
  tablas `OK`.
- `v_control_stock`: `0` diferencias.
- Datos T5 conservados: `1` solicitud, `1` ingreso, `1` detalle de ingreso,
  `2` filas de bitacora de compras.
- Stock `MAT-DEMO-01`: `11`.
- Documentos: `5` filas en `visita_documento`; `LENGTH(imagen)` coincide con
  `tamano_bytes` y `SHA2(imagen, 256)` coincide con `hash_sha256` en las cinco.

## 3. Prueba Java + TLS contra 8.4

Se creo un usuario tecnico temporal en el servidor aislado, con un rol por
defecto y `REQUIRE SSL`. Se ejecuto el repositorio Java real
(`ComprasRepository`) con una configuracion temporal equivalente a
`app.properties`, usando `db.sslMode=REQUIRED` para el servidor de prueba.

Salida real:

```text
admin_id=2
proveedores=0
solicitudes=1
ingresos=1
devoluciones=0
bitacora=2
extravios=0
rechazo_sesion_invalida=OK
```

Esto valida el conector JDBC, la funcion de diagnostico, los grants por rol y
los procedimientos de listado de T5 contra 8.4. No se escribieron datos de
negocio: la unica llamada de escritura probada fue una devolucion con persona
invalida, que fue rechazada antes de insertar.

## 4. Conclusion

MySQL 8.4.9 es compatible con el esquema, los triggers, las funciones, los
procedimientos, los datos y el acceso Java/TLS probados. La produccion puede
seguir en 8.0.46 hasta que exista una ventana de mantenimiento y una prueba en
el equipo definitivo.

## 5. Checklist para una actualizacion futura

1. Respaldo completo y verificacion del respaldo.
2. Probar la actualizacion sobre una copia, nunca directamente en produccion.
3. Preferir una actualizacion in-place sobre una copia del datadir, porque el
   servidor 8.4 conserva los triggers del diccionario de datos.
4. Si se usa dump/restore, no importar el dump 8.0 sin tratar los triggers de
   una sentencia: usar `--skip-triggers` y recrear los triggers desde los
   scripts del proyecto, o aplicar el workaround de este documento.
5. Validar 24/38/4/3/56, `v_control_stock` en cero, los datos T5, los hashes de
   documentos y la conexion Java/TLS.
6. Mantener el respaldo y un plan de rollback durante la ventana.
7. Revisar que la cuenta tecnica use `caching_sha2_password`; MySQL 8.4 ya no
   habilita `mysql_native_password` por defecto.

## 6. Nota sobre el dump y la seguridad

Los dumps de produccion contienen datos reales, imagenes y posibles datos
personales. Se usaron solo en el servidor aislado y se eliminaron al terminar
la prueba. No se deben guardar en Git, ZIP, correo ni en el escritorio.
