# Plan de construcción — Sistema de Inventario RR.HH. (JavaFX + MySQL)

**Proyecto:** prácticas 2026 · Dirección de Recursos Humanos, Congreso de la República de Guatemala
**Versión del plan:** 2.1 · **Fecha:** 17 de noviembre de 2026
**Base técnica:** modelo de datos v4.9 instalado; v5 de cuentas individuales preparado · Java + JavaFX · MySQL 8.4.13 LTS (producción inventario, puerto 3307) · JDBC

---

## 0. Contexto para la conversación principal (copiar tal cual)

**Estado al 16-nov-2026**

| Pieza | Estado |
|---|---|
| Entrega 1 (auditoría de la v2) | Aprobada |
| Entrega 2 (modelo optimizado) | v4.9 aplicada a la base principal el 16-nov-2026: 18 tablas, 30 triggers, 4 vistas y 18 procedimientos. v5 está preparada localmente, pendiente de pruebas e instalación. |
| Pruebas de integridad | Regresión v4.9/v5 revalidada en MySQL 8.4.13 LTS: UUID idempotente, eliminación de `no_contrato`, constancia, inventario mensual, carga inicial, bootstrap BCrypt, catálogo y varios carnets con impresoras distintas. `v_control_stock` no mostró diferencias. |
| Migración desde v2 | Cerrada: apareció el DDL original, pero el diagnóstico no encontró una base v2 ni datos que migrar. El DDL se conserva como referencia y no se ejecuta. |
| Entrega 3 (procedimientos) | Visita completa, merma, comprobante, búsqueda, constancia mensual de carnets, inventario mensual RRHH, alta inicial, v4.8 de usuarios y v4.9 de catálogo están validados e instalados. v5 agrega cuentas individuales y administración de usuario, pendiente de prueba. OPERADOR no tiene escritura ni lectura directa de catálogo; usa procedimientos. |
| Aplicación Java | Base técnica creada: configuración externa, conexión JDBC y modelos iniciales. Falta login empresarial y sesión individual. |
| Pendiente del área | Costos o valorización y decisión sobre reportes semanales. La estructura de Excel ya define constancia de carnets e inventario mensual RRHH; el teléfono queda opcional y la ubicación física se registra como texto. |

**Siguientes pasos, en orden:** (1) JavaFX: configuración, bootstrap, login y turno; (2) visita/carnets; (3) procedimientos y pantallas de compras, reportes y bienes.

**Reglas que no cambian:** una sola bodega; cantidades enteras, decimales solo en costos; ID de empleado **no** es único; `no_contrato` y `partida` no se guardan; entregas inmutables y sin anulación ("detener" = cancelar antes de confirmar); fecha generada por el servidor; `id_material` lo asigna el departamento; roles OPERADOR, ENCARGADO y DESARROLLADOR con cuentas individuales; quien inicia sesión atiende automáticamente sus movimientos y cada carné registra además quién lo imprimió; los bienes no pasan por kardex; repositorio privado y **sin contraseñas**. Las visitas se buscan por período, ID o nombre/apellidos. Los carnets usan modelo liviano: se registra el código al entregarlo, sin catálogo previo de códigos.

---

## 1. Objetivo y alcance

**Objetivo.** Reemplazar el control manual de materiales y bienes del departamento por una aplicación de escritorio que registre cada entrega, devolución, extravío, compra e ingreso con trazabilidad completa, y que produzca los reportes diarios y mensuales sin transcribir a mano.

**Dentro del alcance**

1. Autenticación, usuarios y roles.
2. Catálogo de materiales y de personal que atiende.
3. Visitas del empleado: entrega, devolución y extravío de carnet (con denuncia), varias líneas por visita.
4. Compras: solicitud → ingreso con estado del material → devolución al proveedor.
5. Kardex (historial de stock) y reportes diarios y mensuales exportables a Excel.
6. Reportes con estado (PENDIENTE, OBSERVADO, APROBADO) para faltas, fallas y reportes periódicos.
7. Bienes del resguardo (60 activos): verificación física con historial y enlace del faltante a su reporte.

**Fuera del alcance (por ahora):** código institucional (es de practicantes, a futuro); varias bodegas; anulación de entregas; entrega de bienes a empleados (supuesto sin confirmar: solo se resguardan); catálogo de empleados.

## 2. Decisiones, supuestos y pendientes

| Tema | Estado | Supuesto provisional (no bloquea) |
|---|---|---|
| Exportación Excel | Definida | Constancia mensual por renglón e inventario mensual RRHH. Para materiales: saldo inicial, entradas, salidas y saldo final obtenidos del kardex. Recepción y Cafetería no se separan mientras exista una sola bodega. |
| Costos y valorización | Pendiente del área | `precio_material` es opcional; no se calcula valor de inventario todavía. |
| Teléfono del empleado | Definido | Columna `telefono` opcional; la pantalla la muestra, no la exige. |
| Ubicación física | Definida | Texto libre, sugerido desde la última visita del mismo ID. |
| Bienes no se entregan | Supuesto sin confirmar | Solo se verifican. |
| Versión de MySQL | Recomendación | MySQL 8.0 llegó a fin de soporte el 30-abr-2026: usar **8.4 LTS** en la versión final (la sintaxis del modelo es compatible; falta probarla). |

## 3. Análisis de tus proyectos anteriores

Revisé los tres: **Cine Kinal**, **Taller-Prestamos** y **Auditoría usuario-producto**. Esto es lo que veo de cómo trabajas y qué conviene llevarse o cambiar.

### 3.1 Qué es cada uno

| | Cine Kinal | Taller-Prestamos | Auditoría usuario-producto |
|---|---|---|---|
| Tamaño (controladores + repositorios + servicios) | 17 controladores, 11 repositorios, 6 servicios, ≈5,200 líneas | 4 controladores, 3 repositorios, 3 servicios, ≈400 líneas de controladores | 7 controladores, 1 repositorio con interfaz, ≈550 líneas de controladores |
| Base de datos | 7 archivos SQL numerados (tablas, datos, procedimientos por tema) + uno completo | 1 archivo con tablas, datos, 8 procedimientos y 1 vista | 1 archivo; solo usuarios |
| Lo más sólido | Roles jerárquicos con `PermissionService`, flujo de solicitudes con aprobación, ayudante `Db` con `RowMapper`, restricción `UNIQUE` para no vender el mismo asiento dos veces | Código pequeño y claro; estados con enum (`LoginStatus`, `RegisterStatus`, `UpdateStatus`); detecta el error de duplicado por código (`1062`) | Interfaz del repositorio (`UserInterface`); documento de diseño (`docs/`); identidad visual cuidada con CSS |

### 3.2 Patrón de trabajo que reconozco (y que está bien)

1. **Capas claras**: `config / controller / model / repository / service / utils / view`, con FXML y CSS separados. Se mantiene.
2. **Todo acceso a datos por procedimientos almacenados**, llamados con `CallableStatement`. Se mantiene (es además lo que pide la Entrega 3).
3. **Estados como enum** en vez de booleanos o textos sueltos. Se mantiene y se amplía.
4. **Scripts SQL numerados** y comentados (en Cine). Se mantiene: ya lo sigue la v4.
5. **Configuración de conexión en un `Enviroment.java` ignorado por Git** (en Cine). Es la intención correcta; se mejora (ver 3.3).
6. **El mismo flujo de aprobación** (Cine: `Solicitudes`) que aquí pide el reporte PENDIENTE → OBSERVADO → APROBADO. Reutilizarás el patrón, no inventarás uno nuevo.
7. **Documentas** (README, `docs/`). Se mantiene.

### 3.3 Hallazgos: lo que no llevaría a una aplicación "seria"

| # | Hallazgo (dónde) | Riesgo | Qué haríamos |
|---|---|---|---|
| 1 | **Contraseñas en texto plano**: las tres bases guardan la contraseña tal cual y el login la compara dentro de SQL (`where … password = password_p`); en Auditoría el procedimiento incluso **devuelve** la contraseña y el modelo `User` la guarda. Las columnas son `varchar(35)` y `varchar(60)`, demasiado cortas para un hash. | Cualquiera con acceso a la base ve todas las contraseñas. En un sistema institucional es el punto más grave. | Guardar solo hash (bcrypt o Argon2id) en `password_hash varchar(255)` (ya está así en la v4). Verificar **en Java**, no en SQL. |
| 2 | **Credenciales en archivos compartidos**: `Enviroment.java` y los `.sql` (`create user … identified by '…'`) llevan usuario y contraseña; el mismo usuario `IN4AV` con `GRANT ALL` en las tres bases, y la misma contraseña en dos proyectos. El `.gitignore` de Cine protege el `.java`, pero el `.sql` y los `.zip` sí viajan. | Si el zip se comparte, se comparten las credenciales. | Configuración **fuera** del código (archivo local o variable de entorno), usuario de aplicación con permisos mínimos (`07_permisos_plantilla.sql`), contraseña nunca en SQL ni en Java. **Recomendación inmediata:** cambiar esa contraseña donde siga en uso, porque ya viajó en archivos. |
| 3 | **Una sola `Connection` compartida** (singleton `ConexionDB` / `DBConnection`) y `Db.update` en autocommit. | Una conexión abierta globalmente complica errores y trabajo en segundo plano. | Abrir/cerrar una conexión JDBC por llamada de repositorio. Las escrituras críticas ya son procedimientos transaccionales; un pool se agrega solo si el uso real lo justifica. |
| 4 | **Los servicios se tragan el error**: `catch (Exception e) { return false / null }` en casi todos los servicios. | Se pierde la causa; "no se pudo" sin saber por qué. | Excepciones tipadas (`ReglaDeNegocio`, `DatoInvalido`, `Duplicado`, `Infraestructura`) y mensajes claros al usuario. |
| 5 | **Errores por consola**: `System.out.println` / `printStackTrace`. | No queda registro en el equipo del departamento. | Logging a archivo (SLF4J + Logback), sin datos sensibles. |
| 6 | **Esquema creado desde Java**: en Cine, si falla un procedimiento, `EmployeeRepository` ejecuta `create table if not exists ReportesEmpleados…` desde el `catch`. | La base y la app pueden quedar desalineadas sin que nadie lo note. | El esquema se crea **solo** con los scripts versionados; la app nunca ejecuta DDL. |
| 7 | **Estado en memoria**: `CHECKED_IN_TICKETS` (entradas ya verificadas) vive en un `Set` de Java. | Al cerrar la app se pierde. | Todo estado de negocio vive en la base. |
| 8 | **Consultas en el hilo de la interfaz**: solo 1 de 17 controladores de Cine usa hilos aparte (`BuyTicketController`). | La ventana se congela si la base tarda. | Toda consulta o escritura en un `Task` con indicador de progreso. |
| 9 | **Controladores muy grandes** (`BuyTicketController` ≈550 líneas, `ManageUsersController` ≈540) y servicios instanciados dentro de cada controlador (`new Service()`). | Difícil de probar y de cambiar. | Controladores delgados; lógica de caso de uso en el servicio; servicios entregados por constructor (sin framework). |
| 10 | **`drop database if exists` al inicio** de los scripts de las tres bases ("seguro de volver a correr: borra y recrea"). | En un sistema con datos reales borra todo sin aviso. | Ya corregido en la v4 (sin `DROP`; falla con error 1050 si algo existe). |
| 11 | **Sin pruebas automatizadas** y carpetas `build/` con clases viejas dentro de los zips (en Taller conviven clases en español e inglés de una renombrada anterior). | Cambios sin red de seguridad; zips pesados y confusos. | Pruebas (sección 9) y `build/`, `dist/` fuera del repositorio. |
| 12 | **Redundancia en el esquema** (Auditoría): `varchar(50) … check(length(name)<=50)` repite el límite del tipo. | Ruido. | Un `CHECK` solo cuando agrega una regla (como en la v4). |

**Veredicto.** ¿Lo hacemos así? **Sí en la estructura** (capas, procedimientos, enums, SQL numerado, documentación): es una base sana y coherente. **No en ocho cosas** que sí son de un nivel distinto cuando el dato es real: contraseñas, credenciales, conexión/transacciones, manejo de errores, logging, hilos, esquema desde Java y pruebas. Ninguna exige reescribir tu estilo; se agregan piezas pequeñas debajo de lo que ya haces.

## 4. Arquitectura propuesta

```
 VISTA          FXML + CSS (SceneBuilder)
    │  eventos del usuario
    ▼
 CONTROLADOR    Solo eventos y binding. Sin SQL ni reglas
    │  llama a un caso de uso
    ▼
 SERVICIO       Caso de uso + transacción + permisos
    │  pide datos
    ▼
 REPOSITORIO    Solo llamadas a procedimientos y SELECT
    │  JDBC (una conexión por llamada)
    ▼
 MySQL          Reglas: CHECK, FK, triggers, procedimientos

 Transversales: configuración externa · errores tipados · log · sesión
```

**Principios**

1. La **base de datos defiende sus reglas** (CHECK, FK, triggers); Java no las duplica, las traduce a mensajes.
2. **Un caso de uso de escritura = un procedimiento transaccional.** Confirmar una visita llama una sola vez al procedimiento; cancelar descarta la lista en pantalla sin tocar la base.
3. El **controlador no decide permisos**: el servicio los valida con el rol de la sesión. Ocultar un botón es comodidad, no seguridad.
4. **Nada de estado de negocio en memoria.** La sesión y el responsable de turno son contexto temporal de interfaz; cada movimiento confirmado persiste sus IDs en MySQL.

**Estructura de paquetes** (sigue la tuya):

```
org.<tu-paquete>.inventario
 ├─ config        AppConfig, Db
 ├─ controller    LoginController, VisitaController, MaterialesController, ...
 ├─ model         records y enums (Rol, TipoMovimiento, EstadoReporte, ...)
 ├─ repository    MaterialRepository, VisitaRepository, KardexRepository, ...
 ├─ service       VisitaService, CompraService, ReporteService, ...
 ├─ security      PasswordHasher, Permisos
 ├─ error         ReglaDeNegocioException, DuplicadoException, ...
 ├─ util          SceneManager, Alertas, Validaciones
 └─ view          *.fxml    (resources/styles/*.css)
```

**Detalles técnicos que propongo**

- **Java 21** (tu código ya usa `switch` con flecha y `instanceof` con patrón, así que Java 16+ no es novedad): permite `record` para los objetos de datos.
- **Maven** (también funciona dentro de NetBeans) para manejar dependencias en vez de copiar `.jar` a mano.
- Base inicial de dependencias: **MySQL Connector/J**, **JavaFX**, **bcrypt** (`at.favre.lib:bcrypt`) y **JUnit 5**. Apache POI se agrega al iniciar exportación Excel. Un pool y logging externo se agregan solo si la primera versión los necesita.

### 4.1 Piezas clave (muestras)

**Configuración externa** — la contraseña no está en el código:
```java
public final class AppConfig {
    // Lee ~/.inventario-rrhh/app.properties o variables de entorno; falla con mensaje claro si falta algo.
    public static Connection abrirConexion() throws SQLException {
        return DriverManager.getConnection(
            requerido("db.url"),
            requerido("db.usuario"),
            requerido("db.clave")
        );
    }
}
```

Cada escritura crítica llama un único procedimiento que ya hace `START TRANSACTION` / `COMMIT` / `ROLLBACK`; Java no arma transacciones de stock por su cuenta.

**Traducir los errores de MySQL** — los `SIGNAL` de los triggers de la v4 (SQLSTATE `45000`) llegan con mensaje en español, listo para mostrar:
```java
static RuntimeException traducir(Exception e) {
    if (e instanceof SQLException sql) {
        if ("45000".equals(sql.getSQLState())) return new ReglaDeNegocioException(sql.getMessage());
        return switch (sql.getErrorCode()) {
            case 1062 -> new DuplicadoException("Ya existe un registro con ese dato.");
            case 3819 -> new DatoInvalidoException("Un dato no cumple una regla de la base.");   // CHECK
            case 1452 -> new DatoInvalidoException("Se hace referencia a algo que no existe.");  // FK
            default   -> new InfraestructuraException("Error de base de datos.", sql);            // se registra en el log
        };
    }
    return e instanceof RuntimeException r ? r : new InfraestructuraException("Error inesperado.", e);
}
```

**Contraseñas** — hash en Java, nunca en SQL:
```java
String hash = BCrypt.withDefaults().hashToString(12, clave.toCharArray());
boolean ok  = BCrypt.verifyer().verify(clave.toCharArray(), hashGuardado).verified;
```
El procedimiento de login solo devuelve `id_usuario, password_hash, rol, activo` **por nombre de usuario**; la comparación se hace en `PasswordHasher`.

**Hilos** — que la ventana no se congele:
```java
Task<List<Material>> tarea = new Task<>() { protected List<Material> call() { return materialService.listar(); } };
tarea.setOnSucceeded(e -> tabla.setItems(FXCollections.observableList(tarea.getValue())));
tarea.setOnFailed(e -> Alertas.error(tarea.getException()));
progreso.visibleProperty().bind(tarea.runningProperty());
new Thread(tarea, "carga-materiales").start();
```

## 5. Flujo transaccional de las operaciones críticas

### 5.1 Confirmar una visita (entrega / devolución / extravío)

1. La pantalla arma **en memoria** el encabezado y las líneas. Al teclear el ID de empleado consulta `v_ultima_visita_empleado` y **sugiere** nombre, renglón y ubicación (para evitar duplicados por digitación).
2. **Cancelar** = descartar lo que está en pantalla. No hay nada en la base.
3. **Confirmar** = una llamada a `sp_registrar_visita_idempotente(...)` con UUID generado una vez al abrir el formulario. Recibe encabezado y líneas JSON, bloquea materiales por `id_material`, inserta visita, carnets y kardex, actualiza stock y confirma todo o revierte todo. Cada línea de carné exige `id_persona_impresion`; una misma visita puede tener varios carnets e impresoras distintas.
4. Una `ENTREGA` ya confirmada **no se anula**: se corrige con una devolución o un `AJUSTE`, con quién y por qué.

### 5.2 Compra

Solicitud (a quién, material, marca, cantidad) → al llegar, registro del ingreso con **estado del material**, quién lo recibió, fecha y hora. Solo las líneas `BUEN_ESTADO` suman stock. Una línea defectuosa se puede devolver al proveedor; eso deja constancia y solo resta stock si la línea había entrado al stock (lo vigila el modelo).

### 5.3 Procedimientos disponibles y pendientes

**Instalados y validados:** visitas e idempotencia, mermas, comprobante, búsqueda, constancia mensual, inventario mensual, alta inicial de material, bootstrap/login BCrypt y catálogo de responsables. v5 de cuentas individuales está preparada y añade actualización administrativa de usuarios; todavía no está instalada. La lista completa vigente de 18 rutinas y el cambio v5 están en `docs/PROCEDIMIENTOS_V4_2.md` y `docs/CAMBIOS_V5.md`.

**Pendientes para fases posteriores:** alta normal y desactivación de materiales, ajustes, solicitudes de compra, ingresos, devoluciones a proveedor, reportes emitidos, verificación de bienes y listados de kardex. Ninguna pantalla de esas áreas se programa como si el procedimiento ya existiera.

## 6. Roles y seguridad

**Matriz para la primera aplicación:**

| Función | OPERADOR | ENCARGADO | DESARROLLADOR |
|---|:-:|:-:|:-:|
| Registrar visitas, entregas, devoluciones, extravíos | ✓ | ✓ | ✓ |
| Solicitar compra, registrar ingreso, devolver al proveedor | Próxima fase | Próxima fase | Próxima fase |
| Verificar bienes | Próxima fase | Próxima fase | Próxima fase |
| Crear reportes | Próxima fase | Próxima fase | Próxima fase |
| Observar / aprobar reportes | — | Próxima fase | Próxima fase |
| Ajustar stock (`AJUSTE`) | — | Próxima fase | Próxima fase |
| Crear materiales nuevos | — | ✓ | ✓ |
| Corregir o desactivar materiales y personal | — | ✓ | ✓ |
| Gestionar usuarios | — | ✓ | ✓ |

**Medidas**

1. Contraseñas con hash; nunca en SQL, Java, `.zip` ni repositorio.
2. Usuario de MySQL de la aplicación con permisos mínimos (`07_permisos_plantilla.sql`): sin `DELETE`, sin `UPDATE` de stock, sin escritura directa del historial.
3. Los permisos se validan en el **servicio**, no solo en la pantalla.
4. Cuenta individual: al entrar, la persona ligada a la sesión queda como responsable de toda visita/movimiento; cada carné además exige elegir la persona impresora por línea. Bloqueo de pantalla por inactividad es recomendado.
5. Registro de eventos sensibles (inicios de sesión fallidos, cambios de rol/clave, ajustes de stock) en el log.
6. Respaldo programado con `mysqldump` y prueba de restauración documentada.

## 7. Interfaz de usuario

| Pantalla | Función clave |
|---|---|
| Inicio de sesión | Usuario/clave individual; mensaje genérico ante error. Tras login confirma la persona asociada a la cuenta. |
| Panel principal | Barra lateral + área central; muestra cuenta, rol y responsable visible. |
| Nueva visita | Búsqueda por ID o nombre/apellidos; sugerencia de visita anterior; tabla de líneas; Confirmar/Cancelar. Quien atiende viene de la sesión; cada carné pide impresora. |
| Materiales | Consulta desde el inicio; alta, edición y desactivación se agregan cuando existan sus procedimientos. |
| Compras | Solicitud → Ingreso (estado por línea) → Devolución al proveedor. |
| Kardex y reportes | Filtros por material y rango; diario y mensual; exportar a Excel. |
| Reportes con estado | Bandeja por estado; observar con comentario obligatorio; volver a PENDIENTE al corregir; aprobar. |
| Bienes | Lista con estado (PENDIENTE / ENCONTRADO / FALTANTE), registro de verificación, enlace del faltante a su reporte. |
| Usuarios y personal | Solo ENCARGADO y DESARROLLADOR. |

**Criterios de usabilidad:** operación con teclado (Enter/Tab) porque la captura es repetitiva; mensajes en español claro; confirmación antes de acciones irreversibles; estados con color **y** texto (no solo color); tablas con búsqueda y orden.

## 8. Reportes y Excel

- Hay dos tipos de exportación: constancia mensual de entrega de carnets por renglón e informe mensual de inventario RRHH. La especificación visual, columnas y nombres está en `docs/ESPECIFICACION_EXPORTACIONES_EXCEL.md`.
- Fuente única del inventario: el **kardex** (inmutable). Por eso un reporte aprobado se puede regenerar idéntico.
- Reporte por periodo: para cada material, saldo inicial (último `stock_posterior` anterior al periodo), entradas, salidas y saldo final.
- Exportación con **Apache POI**; prueba con un archivo de referencia ("golden file") para detectar cambios accidentales. El resguardo de bienes patrimoniales es un tercer tipo futuro: no sustituye el informe mensual de materiales.
- Valorización: queda preparada (`precio_material` opcional) pero sin cálculo hasta confirmar costos.

## 9. Calidad

| Nivel | Qué se prueba | Herramienta |
|---|---|---|
| Base de datos | Reglas, triggers, inmutabilidad, coherencia stock/kardex | Regresión v5 en `inventario_rrhh_prueba` antes de instalar |
| Servicios | Casos de uso con repositorios simulados (permisos, flujo de reportes, cancelación) | JUnit 5 |
| Repositorios | Procedimientos contra una base de prueba real | JUnit 5 + base `inventario_rrhh_prueba` (o contenedor si hay Docker) |
| Interfaz | Recorridos principales a mano con lista de verificación; automatizar solo lo crítico | Lista de verificación |

**Definición de terminado para cada funcionalidad:** pasa sus pruebas; manejo de errores con mensaje claro; sin SQL en controladores; sin credenciales; registrada en el log; documentada en el README.

## 10. Repositorio y despliegue

- **Repositorio privado** al terminar la app. `.gitignore`: `build/`, `dist/`, `target/`, `*.log`, configuración local, `*.zip`.
- Se versiona `config.example.properties` **sin valores reales**; cada equipo crea su `app.properties`.
- Historial ordenado: rama `main` + una rama por funcionalidad; mensajes de commit en español, cortos y específicos.
- **Empaquetado**: `jpackage` para generar un instalador de Windows con su propio Java.
- **Instalación en el departamento**: en una base nueva, `00_ejecutar_todo.sql` seguido de permisos; en la base actual ya instalada no se repite ese archivo. Las cuentas técnicas se crean fuera de Git, `app.properties` queda fuera del repositorio y JavaFX crea el primer DESARROLLADOR.

## 11. Plan de trabajo por fases

Esfuerzo relativo: **S** pequeño · **M** mediano · **L** grande. (No pongo fechas porque dependen de tu horario de prácticas.)

| Fase | Objetivo | Entregables | Criterio de aceptación | Esf. |
|---|---|---|---|:-:|
| **F0** | Base validada | v4.9 instalada, regresión y permisos técnicos aprobados | `v_control_stock` sin diferencias; 60 bienes cargados | Hecha |
| **F1** | Procedimientos iniciales | Visitas, carnets, búsqueda, inventario, usuarios y catálogo | 18 procedimientos v4.9 validados; v5 pendiente de pruebas | Hecha / ampliación pendiente |
| **F2** | Esqueleto de la app | Maven, configuración externa, login BCrypt, sesión, shell y selector de turno | Bootstrap y login empresarial funcionales | Activa |
| **F3** | Catálogos | Personal de turno y usuarios empresariales | ENCARGADO/DESARROLLADOR administran sin borrar historial | M |
| **F4** | **Visitas** (núcleo) | Pantalla de visita con sugerencia por ID, líneas, confirmar/cancelar e impresora por carné | Una visita con varios carnets queda en una transacción; un fallo no deja nada a medias | L |
| **F5** | Compras | Solicitud, ingreso con estado, devolución al proveedor | El stock sube solo con líneas en buen estado | M |
| **F6** | Kardex y reportes | Consulta, diario/mensual, Excel, flujo de reportes con estado | El Excel coincide con la plantilla del lunes | L |
| **F7** | Bienes | Lista, verificación, enlace del faltante al reporte | Un faltante no se guarda sin su reporte FALTA | M |
| **F8** | Endurecimiento | Pruebas, bloqueo por inactividad, log, `jpackage`, respaldo, README y manual | Instalación limpia en otro equipo siguiendo el README | M |

**Ruta crítica:** F0 → F1 → F2 → F4. Lo demás puede reordenarse según lo que pida el departamento.

## 12. Riesgos

| Riesgo | Impacto | Mitigación |
|---|---|---|
| Instalación en una segunda PC o servidor | Medio | Probar backup/restauración, conexión y permisos con una cuenta técnica no-root antes de distribuir. |
| Plantilla Excel distinta a la supuesta | Medio | Reportes derivados del kardex; solo cambia la capa de exportación. |
| Cuenta técnica expuesta fuera de RRHH | Alto | MySQL solo en localhost/LAN interna; configuración fuera de Git; API/VPN antes de nube. |
| Cuenta compartida | Medio | Persona que atiende obligatoria; bitácora; bloqueo por inactividad. |
| Dos operaciones a la vez sobre el mismo material | Medio | `select … for update`, orden fijo por `id_material`, validación de `stock_anterior`. |
| Credenciales ya expuestas en zips anteriores | Alto | Cambiar la contraseña donde siga en uso; no repetir el patrón. |
| MySQL 8.0 en la PC actual | Medio | Mantener respaldos y probar MySQL 8.4 LTS en una copia antes de actualizar producción. |

## 13. Preguntas abiertas

1. ¿Qué versión de JDK y Maven están disponibles en la laptop de desarrollo y en la PC objetivo?
2. Designar la PC/servidor de la LAN de Base de Datos y las PCs autorizadas. La primera versión no usa nube.
3. ¿Quién puede crear materiales, hacer ajustes y administrar las cuentas empresariales: DESARROLLADOR, ENCARGADO o ambos?

## 14. Cómo continuar

La siguiente conversación continúa F2: *"Instala Maven, prueba la conexión JDBC y crea login individual con bootstrap y administración de usuarios, siguiendo v5."* Cada fase termina con lo ejecutado, las pruebas y lo pendiente.
