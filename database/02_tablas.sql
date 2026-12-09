-- ============================================================
-- 02_tablas.sql  (v4.3)
-- Columnas, llaves primarias y UNIQUE. Las FK, CHECK e indices van en 03.
-- A proposito NO usa "create table if not exists": si ya existe una tabla
-- con el mismo nombre debe fallar con error 1050 y no pasar en silencio.
-- En ese caso seguir migracion/migracion_desde_v2.sql.
-- Requiere 01_crear_bd.sql.
--
-- CAMBIOS v3 -> v4 (detalle y ejemplos en docs/MEJORAS_V4.md):
--   [M5] personal_atencion (catalogo) reemplaza al texto libre atendido_por / recibido_por / verificado_por
--   [M1] devoluciones_proveedor se liga a la linea de ingreso (id_detalle_ingreso) y pierde id_material
--   [M2] detalle_visita.id_detalle_origen: vinculo opcional de una devolucion con su entrega
--   [M8] user_status -> activo (mismo nombre que materiales.activo y personal_atencion.activo)
--   La vista v_bienes_estado se movio a 05_vistas.sql (este archivo solo tiene tablas).
--
-- CAMBIOS v4 -> v4.1 (detalle en docs/CAMBIOS_V4_1.md):
--   [F1] usuarios.id_persona: cada usuario del sistema se liga a su ficha en personal_atencion (un usuario por persona)
--   [F2] visita_documento: imagen del comprobante firmado (foto escaneada) de cada visita
-- CAMBIOS v4.2 -> v4.3 (detalle en docs/SEGURIDAD_Y_PERMISOS.md):
--   [F3] visitas.uuid_operacion: evita que una visita se registre dos veces tras doble clic o reintento
--
-- IMPORTANTE (R-01): este archivo es el esquema BASE v4.3, no el esquema final.
-- No ejecutarlo solo en una instalacion nueva. El procedimiento documentado es
-- 00_ejecutar_todo.sql, que aplica las migraciones versionadas en orden. En particular:
--   * cambios/v5_cuentas_individuales.sql deja usuarios.id_persona NOT NULL.
--   * cambios/v5_4_compras_ingresos_devoluciones.sql deja ingresos.id_solicitud_compra
--     NOT NULL y agrega detalle_ingreso.id_detalle_solicitud y detalle_ingreso.material_adicional.
-- No adelantar esas columnas aqui: v5_4 las agrega y fallaria por duplicado.
-- Para una base existente aplicar solo las migraciones pendientes (ver README).
-- ============================================================

use inventario_recursos_humanos_in4av;

-- ---------- USUARIOS DEL SISTEMA (no son los empleados que reciben material) ----------
-- Cada cuenta es individual: OPERADOR = trabajadora; ENCARGADO = licenciado; DESARROLLADOR.
create table usuarios (
    id_usuario      int unsigned not null auto_increment,
    usuario         varchar(25)  not null,
    password_hash   varchar(255) not null,            -- solo hash (Argon2id o bcrypt) generado desde Java
    nombre_completo varchar(100) null,
    id_persona      int unsigned null,               -- [F1] base v4.3; v5_cuentas_individuales.sql la deja NOT NULL
    rol             varchar(15)  not null default 'OPERADOR',   -- el rol por defecto es el de menos privilegio
    activo          boolean      not null default true,
    constraint pk_usuarios         primary key (id_usuario),
    constraint uq_usuarios_usuario unique (usuario),
    constraint uq_usuarios_persona unique (id_persona)   -- [F1] una persona, un usuario (NULL se repite sin problema)
);

-- ---------- PERSONAL QUE ATIENDE (catalogo) [M5] ----------
-- Cada cuenta de negocio se liga a una persona. El catalogo tambien sirve para
-- elegir quien imprimio cada carnet, asi no se duplican nombres en reportes.
-- Nadie se borra: se desactiva.
create table personal_atencion (
    id_persona      int unsigned not null auto_increment,
    nombre_completo varchar(100) not null,
    activo          boolean      not null default true,
    constraint pk_personal_atencion         primary key (id_persona),
    constraint uq_personal_atencion_nombre  unique (nombre_completo)
);

-- ---------- MATERIALES (catalogo + existencias; una sola bodega) ----------
-- cantidad_material solo cambia junto con una fila de kardex (lo garantizan los procedimientos
-- de la Entrega 3 y lo vigila la vista v_control_stock).
create table materiales (
    id_material       varchar(30)   not null,          -- lo asigna el departamento, no es auto_increment
    nombre_material   varchar(100)  not null,
    cantidad_material int unsigned  not null default 0,
    precio_material   decimal(10,2) null,              -- PENDIENTE lunes (costos)
    activo            boolean       not null default true,   -- "borrar" = desactivar; con historial no se puede borrar
    constraint pk_materiales        primary key (id_material),
    constraint uq_materiales_nombre unique (nombre_material)
);

-- ---------- VISITAS DEL EMPLEADO (encabezado; datos del empleado en cada visita) ----------
-- empleado_id NO es unico: la misma persona vuelve varias veces.
create table visitas (
    id_visita        int unsigned not null auto_increment,
    fecha_visita     datetime     not null default current_timestamp,   -- la genera el servidor
    id_usuario       int unsigned not null,            -- cuenta que registro
    id_persona       int unsigned not null,            -- persona real que atendio [M5]
    empleado_id      varchar(20)  not null,            -- ej. 11012
    uuid_operacion   char(36)     null,                -- [F3] UUID de una sola confirmacion; NULL para visitas anteriores
    nombre_1         varchar(60)  not null,
    nombre_2         varchar(60)  null,
    apellido_1       varchar(60)  not null,
    apellido_2       varchar(60)  null,
    ubicacion_fisica varchar(255) not null,            -- PENDIENTE lunes: ¿es el departamento?
    telefono         varchar(20)  null,                -- PENDIENTE lunes: ¿lleva telefono?
    constraint pk_visitas          primary key (id_visita),
    constraint uq_visitas_operacion unique (uuid_operacion)
);

-- Base previa a v4.9: una línea por material y tipo. La migración v4.9
-- reemplaza esta restricción por un índice normal para permitir varios
-- carnets del mismo material en una sola visita.
-- ENTREGA y EXTRAVIO restan stock; DEVOLUCION_EMPLEADO suma.
-- El tipo NO tiene default a proposito: una linea sin tipo no debe convertirse en ENTREGA.
create table detalle_visita (
    id_detalle        int unsigned not null auto_increment,
    id_visita         int unsigned not null,
    id_material       varchar(30)  not null,
    tipo_movimiento   varchar(20)  not null,
    cantidad          int unsigned not null,
    numero_denuncia   varchar(50)  null,               -- obligatorio solo en EXTRAVIO
    id_detalle_origen int unsigned null,               -- solo DEVOLUCION_EMPLEADO: la ENTREGA que devuelve (opcional) [M2]
    observaciones     varchar(255) null,
    constraint pk_detalle_visita       primary key (id_detalle),
    constraint uq_detalle_visita_linea unique (id_visita, id_material, tipo_movimiento)
);

-- ---------- COMPROBANTE FIRMADO DE LA VISITA [F2] ----------
-- Foto escaneada del papel firmado por el empleado. Vive en su propia tabla para que visitas se consulte
-- rapido: NUNCA hacer "select *" sobre esta tabla; pedir las columnas de metadatos y la imagen solo al mostrarla.
-- Inmutable: una firma equivocada se corrige subiendo OTRA imagen; la vigente es la mas reciente de esa visita.
-- La app comprime la imagen antes de guardarla (referencia: JPEG de 1600 px de lado mayor, calidad ~80, unos 200-400 KB).
create table visita_documento (
    id_documento   int unsigned  not null auto_increment,
    id_visita      int unsigned  not null,
    nombre_archivo varchar(120)  not null,
    tipo_mime      varchar(20)   not null,            -- image/jpeg o image/png
    tamano_bytes   int unsigned  not null,            -- debe ser igual al tamano real de la imagen
    hash_sha256    char(64)      not null,            -- huella de la imagen: detecta alteraciones y duplicados
    imagen         mediumblob    not null,            -- hasta 16 MB por limite del tipo; el CHECK exige un maximo de 2 MB
    fecha_subida   datetime      not null default current_timestamp,
    id_usuario     int unsigned  not null,
    id_persona     int unsigned  not null,            -- persona que escaneo y subio el comprobante
    constraint pk_visita_documento primary key (id_documento)
);

-- ---------- COMPRAS: primero la solicitud, luego el ingreso ----------
create table solicitudes_compra (
    id_solicitud_compra int unsigned not null auto_increment,
    fecha_solicitud     datetime     not null default current_timestamp,
    id_usuario          int unsigned not null,
    id_persona          int unsigned not null,         -- persona que hizo la solicitud [M5]
    solicitado_a        varchar(100) not null,         -- ej. "Paqueteria"
    observaciones       varchar(255) null,
    estado              varchar(20)  not null default 'SOLICITADA',
    constraint pk_solicitudes_compra primary key (id_solicitud_compra)
);

create table detalle_solicitud_compra (
    id_detalle_solicitud int unsigned not null auto_increment,
    id_solicitud_compra  int unsigned not null,
    id_material          varchar(30)  not null,
    cantidad_solicitada  int unsigned not null,
    marca                varchar(60)  null,            -- ej. "Tucan"
    constraint pk_detalle_solicitud_compra       primary key (id_detalle_solicitud),
    constraint uq_detalle_solicitud_compra_linea unique (id_solicitud_compra, id_material)
);

-- Llegada del material. Solo las lineas en BUEN_ESTADO suman stock (lo exige un trigger en 04).
create table ingresos (
    id_ingreso          int unsigned not null auto_increment,
    id_solicitud_compra int unsigned null,             -- base v4.3; v5_4 la deja NOT NULL (todo ingreso exige solicitud)
    fecha_ingreso       datetime     not null default current_timestamp,
    id_usuario          int unsigned not null,
    id_persona          int unsigned not null,         -- quien RECIBIO el material [M5]
    observaciones       varchar(255) null,
    constraint pk_ingresos primary key (id_ingreso)
);

-- Base v4.3. cambios/v5_4_compras_ingresos_devoluciones.sql agrega despues:
--   id_detalle_solicitud (FK opcional a detalle_solicitud_compra) y
--   material_adicional (boolean NOT NULL DEFAULT 0).
create table detalle_ingreso (
    id_detalle_ingreso int unsigned not null auto_increment,
    id_ingreso         int unsigned not null,
    id_material        varchar(30)  not null,
    cantidad           int unsigned not null,
    estado_material    varchar(25)  not null,          -- sin default: se declara siempre
    observaciones      varchar(255) null,
    constraint pk_detalle_ingreso       primary key (id_detalle_ingreso),
    constraint uq_detalle_ingreso_linea unique (id_ingreso, id_material, estado_material)
);

-- ---------- DEVOLUCION AL PROVEEDOR [M1] ----------
-- Cada devolucion apunta a la LINEA de ingreso de donde sale el material (de ahi se obtiene el material).
-- Resta stock (fila en kardex) SOLO si esa linea entro al stock, es decir, si estaba en BUEN_ESTADO.
-- Una linea MAL_ESTADO o NO_ES_LO_SOLICITADO nunca sumo stock; devolverla solo deja constancia.
create table devoluciones_proveedor (
    id_devolucion      int unsigned not null auto_increment,
    fecha_devolucion   datetime     not null default current_timestamp,
    id_usuario         int unsigned not null,
    id_persona         int unsigned not null,          -- persona que hizo la devolucion [M5]
    proveedor          varchar(100) not null,
    id_detalle_ingreso int unsigned not null,
    cantidad           int unsigned not null,
    motivo             varchar(255) not null,          -- no es lo solicitado, mal estado, etc.
    constraint pk_devoluciones_proveedor primary key (id_devolucion)
);

-- ---------- KARDEX (historial de stock; base de los reportes diarios y mensuales) ----------
-- cantidad_movimiento: positivo suma, negativo resta.
-- Exactamente UNA de las tres columnas de origen va llena (ninguna si es AJUSTE).
-- Cada UNIQUE de origen impide descontar dos veces la misma linea.
create table kardex (
    id_movimiento       int unsigned not null auto_increment,
    id_material         varchar(30)  not null,
    tipo_movimiento     varchar(25)  not null,
    cantidad_movimiento int          not null,
    stock_anterior      int unsigned not null,
    stock_posterior     int unsigned not null,
    id_detalle_visita   int unsigned null,             -- ENTREGA, EXTRAVIO, DEVOLUCION_EMPLEADO
    id_detalle_ingreso  int unsigned null,             -- INGRESO
    id_devolucion       int unsigned null,             -- DEVOLUCION_PROVEEDOR
    motivo              varchar(255) null,             -- obligatorio en AJUSTE (incluye la carga inicial)
    id_usuario          int unsigned not null,
    id_persona          int unsigned not null,         -- persona responsable del movimiento [M5]
    fecha_movimiento    datetime     not null default current_timestamp,
    constraint pk_kardex                 primary key (id_movimiento),
    constraint uq_kardex_detalle_visita  unique (id_detalle_visita),
    constraint uq_kardex_detalle_ingreso unique (id_detalle_ingreso),
    constraint uq_kardex_devolucion      unique (id_devolucion)
);

-- ---------- REPORTES CON ESTADO: PENDIENTE -> OBSERVADO -> PENDIENTE -> APROBADO ----------
-- reportes guarda solo el estado actual; quien reviso, cuando y que observo vive en historial_reporte.
create table reportes (
    id_reporte     int unsigned  not null auto_increment,
    id_emisor      int unsigned  not null,
    tipo_reporte   varchar(20)   not null,
    titulo         varchar(120)  not null,
    descripcion    varchar(1000) null,
    periodo_inicio date          null,
    periodo_fin    date          null,
    estado         varchar(15)   not null default 'PENDIENTE',
    fecha_envio    datetime      not null default current_timestamp,
    constraint pk_reportes primary key (id_reporte)
);

create table historial_reporte (
    id_historial    int unsigned not null auto_increment,
    id_reporte      int unsigned not null,
    estado_anterior varchar(15)  null,                 -- NULL solo en el alta del reporte
    estado_nuevo    varchar(15)  not null,
    id_usuario      int unsigned not null,
    comentario      varchar(255) null,                 -- obligatorio al pasar a OBSERVADO
    fecha_cambio    datetime     not null default current_timestamp,
    constraint pk_historial_reporte primary key (id_historial)
);

-- ---------- BIENES (activos fijos del resguardo; unicos por No. Bien, sin kardex) ----------
create table bienes (
    no_bien          varchar(20)   not null,           -- ej. DEMO-0001 (asignado por Contabilidad)
    fecha_cargo      date          not null,
    denominacion     varchar(80)   not null,
    descripcion      varchar(1000) not null,           -- texto oficial; incluye marca, modelo y serie
    no_serie         varchar(60)   null,               -- NULL cuando el desplegado dice S/S
    documento_origen varchar(60)   null,
    valor            decimal(12,2) not null,
    constraint pk_bienes primary key (no_bien)
);

-- Cada revision fisica es una fila nueva. Un bien sin filas esta PENDIENTE de verificar.
create table verificaciones_bien (
    id_verificacion    int unsigned not null auto_increment,
    no_bien            varchar(20)  not null,
    fecha_verificacion datetime     not null default current_timestamp,
    id_usuario         int unsigned not null,
    id_persona         int unsigned not null,          -- persona que verifico fisicamente [M5]
    verificacion       varchar(10)  not null,          -- ENCONTRADO | FALTANTE
    estado_fisico      varchar(15)  null,              -- solo si ENCONTRADO
    observaciones      varchar(255) null,
    id_reporte         int unsigned null,              -- solo si FALTANTE: reporte tipo FALTA que lo informa
    constraint pk_verificaciones_bien primary key (id_verificacion)
);
