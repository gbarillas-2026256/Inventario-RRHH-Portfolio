-- ============================================================
-- v5_4_compras_ingresos_devoluciones.sql
-- Modulo de compras: proveedores, solicitudes, documentos de
-- oficio/requisicion, ingresos parciales y devoluciones a proveedor.
--
-- Reglas del plan:
--   * solicitado es un booleano independiente: NO se fuerza a 1.
--   * Todo ingreso exige una solicitud previa (ingresos.id_solicitud_compra NOT NULL).
--   * La recepcion parcial esta permitida.
--   * La sobre-recepcion solo se acepta como detalle_ingreso.material_adicional = 1.
--   * MAL_ESTADO y NO_ES_LO_SOLICITADO se registran, pero solo BUEN_ESTADO mueve stock.
--   * Los IDs de usuario/persona vienen de la sesion; nunca del formulario.
--
-- Se ejecuta sobre la base activa. Despues hay que reaplicar 07_permisos_plantilla.sql.
-- ============================================================

-- ---------- Tablas nuevas ----------
create table if not exists proveedores (
    id_proveedor          int unsigned  not null auto_increment,
    nombre                varchar(100)  not null,
    contacto              varchar(100)  null,
    telefono              varchar(30)   null,
    correo                varchar(120)  null,
    direccion             varchar(200)  null,
    activo                boolean       not null default true,
    fecha_creacion        datetime      not null default current_timestamp,
    id_usuario_creacion   int unsigned  not null,
    id_persona_creacion   int unsigned  not null,
    primary key (id_proveedor),
    unique key uq_proveedores_nombre (nombre),
    key ix_proveedores_activo (activo),
    constraint fk_proveedores_usuario foreign key (id_usuario_creacion) references usuarios (id_usuario),
    constraint fk_proveedores_persona foreign key (id_persona_creacion) references personal_atencion (id_persona)
) engine = innodb;

create table if not exists solicitud_documento (
    id_documento          int unsigned  not null auto_increment,
    id_solicitud_compra   int unsigned  not null,
    tipo_documento        varchar(20)   not null,   -- OFICIO o REQUISICION
    nombre_archivo        varchar(120)  not null,
    tipo_mime             varchar(20)   not null,   -- image/jpeg o image/png
    tamano_bytes          int unsigned  not null,
    hash_sha256           char(64)      not null,
    contenido             mediumblob    not null,
    fecha_carga           datetime      not null default current_timestamp,
    id_usuario            int unsigned  not null,
    id_persona            int unsigned  not null,
    primary key (id_documento),
    key ix_solicitud_documento_solicitud (id_solicitud_compra),
    constraint fk_solicitud_documento_solicitud foreign key (id_solicitud_compra)
        references solicitudes_compra (id_solicitud_compra),
    constraint fk_solicitud_documento_usuario foreign key (id_usuario) references usuarios (id_usuario),
    constraint fk_solicitud_documento_persona foreign key (id_persona) references personal_atencion (id_persona),
    constraint ck_solicitud_documento_tipo check (tipo_documento in ('OFICIO', 'REQUISICION')),
    constraint ck_solicitud_documento_mime check (tipo_mime in ('image/jpeg', 'image/png')),
    constraint ck_solicitud_documento_tamano check (tamano_bytes between 1 and 2097152),
    constraint ck_solicitud_documento_hash check (hash_sha256 regexp '^[0-9a-f]{64}$'),
    constraint ck_solicitud_documento_contenido check (octet_length(contenido) = tamano_bytes)
) engine = innodb;

-- ---------- Columnas nuevas en el esquema parcial existente ----------
alter table solicitudes_compra
    add column id_proveedor int unsigned null after id_persona;

alter table solicitudes_compra
    add column solicitado boolean not null default false after id_proveedor;

alter table solicitudes_compra
    add key ix_solicitudes_compra_proveedor (id_proveedor),
    add constraint fk_solicitudes_compra_proveedor foreign key (id_proveedor) references proveedores (id_proveedor);

-- No se inventa una solicitud para ingresos historicos: si existiera un ingreso
-- sin solicitud, la migracion debe detenerse y resolverse manualmente.
drop procedure if exists sp_v5_4_validar_ingresos_sin_solicitud;
delimiter $$
create procedure sp_v5_4_validar_ingresos_sin_solicitud()
begin
    if exists (select 1 from ingresos where id_solicitud_compra is null) then
        signal sqlstate '45000' set message_text = 'Hay ingresos sin solicitud; corregir antes de aplicar v5_4';
    end if;
end$$
delimiter ;
call sp_v5_4_validar_ingresos_sin_solicitud();
drop procedure if exists sp_v5_4_validar_ingresos_sin_solicitud;

alter table ingresos
    modify column id_solicitud_compra int unsigned not null;

alter table detalle_ingreso
    add column id_detalle_solicitud int unsigned null after id_ingreso,
    add column material_adicional boolean not null default false after estado_material,
    add key ix_detalle_ingreso_detalle_solicitud (id_detalle_solicitud),
    add constraint fk_detalle_ingreso_detalle_solicitud foreign key (id_detalle_solicitud)
        references detalle_solicitud_compra (id_detalle_solicitud);

-- Los registros historicos no tienen linea de solicitud: se conservan como adicionales.
update detalle_ingreso
   set material_adicional = true
 where id_detalle_solicitud is null;

alter table detalle_ingreso
    add constraint ck_detalle_ingreso_adicional check (
        (material_adicional = 0 and id_detalle_solicitud is not null)
        or (material_adicional = 1 and id_detalle_solicitud is null)
    );

alter table devoluciones_proveedor
    add column id_proveedor int unsigned null after id_persona,
    add key ix_devoluciones_proveedor_proveedor (id_proveedor),
    add constraint fk_devoluciones_proveedor_proveedor foreign key (id_proveedor)
        references proveedores (id_proveedor);

-- ---------- Helper de rol ----------
drop function if exists fn_usuario_rol_activo;
delimiter $$
create function fn_usuario_rol_activo(p_id_usuario int unsigned, p_roles varchar(100))
returns boolean
reads sql data
begin
    declare v_rol varchar(15);
    select rol into v_rol
      from usuarios
     where id_usuario = p_id_usuario
       and activo = true;
    return v_rol is not null and find_in_set(v_rol, p_roles) > 0;
end$$
delimiter ;

-- ============================================================
-- Proveedores
-- ============================================================
drop procedure if exists sp_crear_proveedor;
delimiter $$
create procedure sp_crear_proveedor(
    in  p_id_usuario int unsigned,
    in  p_id_persona int unsigned,
    in  p_nombre varchar(100),
    in  p_contacto varchar(100),
    in  p_telefono varchar(30),
    in  p_correo varchar(120),
    in  p_direccion varchar(200),
    out p_id_proveedor int unsigned
)
main: begin
    declare v_persona int unsigned;
    declare v_existe int;
    declare exit handler for sqlexception begin rollback; resignal; end;

    set p_id_proveedor = null;

    if not fn_usuario_rol_activo(p_id_usuario, 'ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Solo ENCARGADO o DESARROLLADOR puede crear proveedores';
    end if;

    select id_persona into v_persona
      from usuarios
     where id_usuario = p_id_usuario
       and activo = true;

    if p_id_persona is null or v_persona is null or v_persona <> p_id_persona then
        signal sqlstate '45000' set message_text = 'La persona de la sesion no corresponde al usuario';
    end if;

    if p_nombre is null or char_length(trim(p_nombre)) = 0 or char_length(trim(p_nombre)) > 100 then
        signal sqlstate '45000' set message_text = 'El nombre del proveedor es obligatorio (maximo 100)';
    end if;

    select count(*) into v_existe
      from proveedores
     where lower(nombre) = lower(trim(p_nombre));

    if v_existe > 0 then
        signal sqlstate '45000' set message_text = 'Ya existe un proveedor con ese nombre';
    end if;

    start transaction;
    insert into proveedores (
        nombre, contacto, telefono, correo, direccion, activo,
        id_usuario_creacion, id_persona_creacion
    ) values (
        trim(p_nombre), nullif(trim(p_contacto), ''), nullif(trim(p_telefono), ''),
        nullif(trim(p_correo), ''), nullif(trim(p_direccion), ''), true,
        p_id_usuario, p_id_persona
    );
    set p_id_proveedor = last_insert_id();
    commit;
end$$
delimiter ;

drop procedure if exists sp_listar_proveedores;
delimiter $$
create procedure sp_listar_proveedores(in p_id_usuario int unsigned)
main: begin
    if not fn_usuario_rol_activo(p_id_usuario, 'OPERADOR,ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Usuario sin permiso para listar proveedores';
    end if;

    select id_proveedor, nombre, contacto, telefono, correo, direccion, activo, fecha_creacion
      from proveedores
     order by activo desc, nombre;
end$$
delimiter ;

-- ============================================================
-- Solicitudes de compra
-- ============================================================
drop procedure if exists sp_crear_solicitud_compra;
delimiter $$
create procedure sp_crear_solicitud_compra(
    in  p_id_usuario int unsigned,
    in  p_id_persona int unsigned,
    in  p_id_proveedor int unsigned,
    in  p_solicitado_a varchar(100),
    in  p_observaciones varchar(255),
    in  p_solicitado boolean,
    in  p_lineas_json longtext,
    out p_id_solicitud int unsigned
)
main: begin
    declare v_persona int unsigned;
    declare v_proveedor_nombre varchar(100);
    declare v_proveedor_activo boolean;
    declare v_solicitado_a varchar(100);
    declare v_lineas int;
    declare v_dup int;
    declare v_invalidas int;
    declare v_id_solicitud int unsigned;
    declare exit handler for sqlexception begin rollback; resignal; end;

    set p_id_solicitud = null;
    drop temporary table if exists tmp_lineas_solicitud;

    if not fn_usuario_rol_activo(p_id_usuario, 'ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Solo ENCARGADO o DESARROLLADOR puede crear solicitudes';
    end if;

    select id_persona into v_persona
      from usuarios
     where id_usuario = p_id_usuario
       and activo = true;

    if p_id_persona is null or v_persona is null or v_persona <> p_id_persona then
        signal sqlstate '45000' set message_text = 'La persona de la sesion no corresponde al usuario';
    end if;

    if p_solicitado is null then
        signal sqlstate '45000' set message_text = 'El indicador solicitado es obligatorio';
    end if;

    if p_id_proveedor is not null then
        select nombre, activo into v_proveedor_nombre, v_proveedor_activo
          from proveedores
         where id_proveedor = p_id_proveedor;
        if v_proveedor_nombre is null or v_proveedor_activo <> true then
            signal sqlstate '45000' set message_text = 'El proveedor no existe o esta inactivo';
        end if;
    end if;

    set v_solicitado_a = coalesce(nullif(trim(p_solicitado_a), ''), v_proveedor_nombre);
    if v_solicitado_a is null or char_length(v_solicitado_a) = 0 then
        signal sqlstate '45000' set message_text = 'Indique el proveedor o el destinatario de la solicitud';
    end if;
    if char_length(v_solicitado_a) > 100 then
        signal sqlstate '45000' set message_text = 'El destinatario supera 100 caracteres';
    end if;

    if p_lineas_json is null then
        signal sqlstate '45000' set message_text = 'La solicitud no tiene lineas';
    end if;
    if json_valid(p_lineas_json) = 0 or json_type(p_lineas_json) <> 'ARRAY' then
        signal sqlstate '45000' set message_text = 'Las lineas de la solicitud no son un arreglo JSON valido';
    end if;

    create temporary table tmp_lineas_solicitud (
        id_material varchar(30) not null,
        cantidad int not null,
        marca varchar(60) null
    ) engine = memory;

    insert into tmp_lineas_solicitud (id_material, cantidad, marca)
    select jt.id_material, jt.cantidad, jt.marca
      from json_table(p_lineas_json, '$[*]' columns (
          id_material varchar(30) path '$.id_material',
          cantidad    int         path '$.cantidad',
          marca       varchar(60) path '$.marca'
      )) as jt;

    select count(*) into v_lineas from tmp_lineas_solicitud;
    if v_lineas = 0 then
        signal sqlstate '45000' set message_text = 'La solicitud no tiene lineas';
    end if;

    select count(*) into v_invalidas
      from tmp_lineas_solicitud
     where id_material is null or char_length(trim(id_material)) = 0
        or cantidad is null or cantidad <= 0;
    if v_invalidas > 0 then
        signal sqlstate '45000' set message_text = 'Hay lineas sin material o con cantidad invalida';
    end if;

    select count(*) into v_dup
      from (select id_material from tmp_lineas_solicitud group by id_material having count(*) > 1) duplicados;
    if v_dup > 0 then
        signal sqlstate '45000' set message_text = 'No se puede repetir el mismo material en una solicitud';
    end if;

    select count(*) into v_invalidas
      from tmp_lineas_solicitud t
      left join materiales m on m.id_material = t.id_material
     where m.id_material is null or coalesce(m.activo, false) = false;
    if v_invalidas > 0 then
        signal sqlstate '45000' set message_text = 'Hay materiales inexistentes o inactivos';
    end if;

    start transaction;
    insert into solicitudes_compra (
        id_usuario, id_persona, id_proveedor, solicitado, solicitado_a, observaciones, estado
    ) values (
        p_id_usuario, p_id_persona, p_id_proveedor, p_solicitado, v_solicitado_a,
        nullif(trim(p_observaciones), ''), 'SOLICITADA'
    );
    set v_id_solicitud = last_insert_id();

    insert into detalle_solicitud_compra (id_solicitud_compra, id_material, cantidad_solicitada, marca)
    select v_id_solicitud, id_material, cantidad, nullif(trim(marca), '')
      from tmp_lineas_solicitud;

    commit;
    set p_id_solicitud = v_id_solicitud;
    drop temporary table if exists tmp_lineas_solicitud;
end$$
delimiter ;

drop procedure if exists sp_listar_solicitudes_compra;
delimiter $$
create procedure sp_listar_solicitudes_compra(in p_id_usuario int unsigned)
main: begin
    if not fn_usuario_rol_activo(p_id_usuario, 'OPERADOR,ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Usuario sin permiso para listar solicitudes';
    end if;

    select s.id_solicitud_compra,
           s.fecha_solicitud,
           s.id_usuario,
           u.usuario,
           s.id_persona,
           p.nombre_completo,
           s.id_proveedor,
           pr.nombre as proveedor,
           s.solicitado_a,
           s.solicitado,
           s.observaciones,
           s.estado,
           (select count(*) from detalle_solicitud_compra ds
             where ds.id_solicitud_compra = s.id_solicitud_compra) as lineas,
           (select coalesce(sum(ds.cantidad_solicitada), 0)
              from detalle_solicitud_compra ds
             where ds.id_solicitud_compra = s.id_solicitud_compra) as total_solicitado,
           (select coalesce(sum(di.cantidad), 0)
              from detalle_ingreso di
              join detalle_solicitud_compra ds on ds.id_detalle_solicitud = di.id_detalle_solicitud
             where ds.id_solicitud_compra = s.id_solicitud_compra) as total_recibido
      from solicitudes_compra s
      join usuarios u on u.id_usuario = s.id_usuario
      join personal_atencion p on p.id_persona = s.id_persona
      left join proveedores pr on pr.id_proveedor = s.id_proveedor
     order by s.fecha_solicitud desc, s.id_solicitud_compra desc;
end$$
delimiter ;

drop procedure if exists sp_listar_detalle_solicitud;
delimiter $$
create procedure sp_listar_detalle_solicitud(
    in p_id_usuario int unsigned,
    in p_id_solicitud int unsigned
)
main: begin
    if not fn_usuario_rol_activo(p_id_usuario, 'OPERADOR,ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Usuario sin permiso para ver el detalle';
    end if;

    if not exists (select 1 from solicitudes_compra where id_solicitud_compra = p_id_solicitud) then
        signal sqlstate '45000' set message_text = 'La solicitud no existe';
    end if;

    select ds.id_detalle_solicitud,
           ds.id_solicitud_compra,
           ds.id_material,
           m.nombre_material,
           ds.cantidad_solicitada,
           ds.marca,
           coalesce((select sum(di.cantidad)
                       from detalle_ingreso di
                      where di.id_detalle_solicitud = ds.id_detalle_solicitud), 0) as cantidad_recibida,
           ds.cantidad_solicitada - coalesce((select sum(di.cantidad)
                                                from detalle_ingreso di
                                               where di.id_detalle_solicitud = ds.id_detalle_solicitud), 0) as cantidad_pendiente
      from detalle_solicitud_compra ds
      join materiales m on m.id_material = ds.id_material
     where ds.id_solicitud_compra = p_id_solicitud
     order by ds.id_detalle_solicitud;
end$$
delimiter ;

-- ============================================================
-- Documentos de la solicitud (oficio / requisicion)
-- ============================================================
drop procedure if exists sp_adjuntar_documento_solicitud;
delimiter $$
create procedure sp_adjuntar_documento_solicitud(
    in  p_id_usuario int unsigned,
    in  p_id_persona int unsigned,
    in  p_id_solicitud int unsigned,
    in  p_tipo_documento varchar(20),
    in  p_nombre_archivo varchar(120),
    in  p_tipo_mime varchar(20),
    in  p_tamano_bytes int unsigned,
    in  p_hash_sha256 char(64),
    in  p_contenido mediumblob,
    out p_id_documento int unsigned
)
main: begin
    declare v_persona int unsigned;
    declare v_hash varchar(64);
    declare exit handler for sqlexception begin rollback; resignal; end;

    set p_id_documento = null;

    if not fn_usuario_rol_activo(p_id_usuario, 'ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Solo ENCARGADO o DESARROLLADOR puede adjuntar documentos';
    end if;

    select id_persona into v_persona
      from usuarios
     where id_usuario = p_id_usuario
       and activo = true;

    if p_id_persona is null or v_persona is null or v_persona <> p_id_persona then
        signal sqlstate '45000' set message_text = 'La persona de la sesion no corresponde al usuario';
    end if;

    if not exists (select 1 from solicitudes_compra where id_solicitud_compra = p_id_solicitud) then
        signal sqlstate '45000' set message_text = 'La solicitud no existe';
    end if;

    if p_tipo_documento is null or p_tipo_documento not in ('OFICIO', 'REQUISICION') then
        signal sqlstate '45000' set message_text = 'Tipo de documento invalido';
    end if;

    if p_nombre_archivo is null or char_length(trim(p_nombre_archivo)) = 0
       or char_length(trim(p_nombre_archivo)) > 120 then
        signal sqlstate '45000' set message_text = 'Nombre de archivo invalido';
    end if;

    if p_tipo_mime is null or p_tipo_mime not in ('image/jpeg', 'image/png') then
        signal sqlstate '45000' set message_text = 'Solo se aceptan imagenes JPG o PNG';
    end if;

    if p_contenido is null or p_tamano_bytes is null or p_tamano_bytes < 1
       or p_tamano_bytes > 2097152 or octet_length(p_contenido) <> p_tamano_bytes then
        signal sqlstate '45000' set message_text = 'La imagen debe pesar entre 1 byte y 2 MB y coincidir con su tamano';
    end if;

    if not ((p_tipo_mime = 'image/png' and left(p_contenido, 8) = 0x89504E470D0A1A0A)
         or (p_tipo_mime = 'image/jpeg' and left(p_contenido, 2) = 0xFFD8)) then
        signal sqlstate '45000' set message_text = 'El contenido no corresponde al tipo MIME declarado';
    end if;

    set v_hash = lower(trim(p_hash_sha256));
    if v_hash is null or v_hash not regexp '^[0-9a-f]{64}$' or v_hash <> sha2(p_contenido, 256) then
        signal sqlstate '45000' set message_text = 'El SHA-256 no coincide con el contenido';
    end if;

    start transaction;
    insert into solicitud_documento (
        id_solicitud_compra, tipo_documento, nombre_archivo, tipo_mime,
        tamano_bytes, hash_sha256, contenido, id_usuario, id_persona
    ) values (
        p_id_solicitud, p_tipo_documento, trim(p_nombre_archivo), p_tipo_mime,
        p_tamano_bytes, v_hash, p_contenido, p_id_usuario, p_id_persona
    );
    set p_id_documento = last_insert_id();
    commit;
end$$
delimiter ;

drop procedure if exists sp_listar_documentos_solicitud;
delimiter $$
create procedure sp_listar_documentos_solicitud(
    in p_id_usuario int unsigned,
    in p_id_solicitud int unsigned
)
main: begin
    if not fn_usuario_rol_activo(p_id_usuario, 'ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Usuario sin permiso para ver documentos';
    end if;

    select d.id_documento, d.id_solicitud_compra, d.tipo_documento, d.nombre_archivo,
           d.tipo_mime, d.tamano_bytes, d.hash_sha256, d.fecha_carga,
           d.id_usuario, d.id_persona
      from solicitud_documento d
     where d.id_solicitud_compra = p_id_solicitud
     order by d.fecha_carga desc, d.id_documento desc;
end$$
delimiter ;

drop procedure if exists sp_obtener_documento_solicitud;
delimiter $$
create procedure sp_obtener_documento_solicitud(
    in p_id_usuario int unsigned,
    in p_id_documento int unsigned
)
main: begin
    if not fn_usuario_rol_activo(p_id_usuario, 'ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Usuario sin permiso para ver documentos';
    end if;

    select id_documento, id_solicitud_compra, tipo_documento, nombre_archivo,
           tipo_mime, tamano_bytes, hash_sha256, contenido, fecha_carga,
           id_usuario, id_persona
      from solicitud_documento
     where id_documento = p_id_documento;
end$$
delimiter ;

-- ============================================================
-- Ingresos
-- ============================================================
drop procedure if exists sp_registrar_ingreso;
delimiter $$
create procedure sp_registrar_ingreso(
    in  p_id_usuario int unsigned,
    in  p_id_persona int unsigned,
    in  p_id_solicitud int unsigned,
    in  p_observaciones varchar(255),
    in  p_lineas_json longtext,
    out p_id_ingreso int unsigned
)
main: begin
    declare v_persona int unsigned;
    declare v_estado_solicitud varchar(20);
    declare v_lineas int;
    declare v_invalidas int;
    declare v_id_ingreso int unsigned;
    declare v_id_detalle_sol int unsigned;
    declare v_id_material varchar(30);
    declare v_cantidad int;
    declare v_estado_material varchar(25);
    declare v_observaciones varchar(255);
    declare v_adicional int;
    declare v_stock int unsigned;
    declare v_id_detalle_ingreso int unsigned;
    declare v_pendientes int;
    declare v_recibidas int;
    declare v_done int default 0;
    declare c_lineas cursor for
        select id_detalle_solicitud, id_material, cantidad, estado_material, observaciones, material_adicional
          from tmp_lineas_ingreso;
    declare continue handler for not found set v_done = 1;
    declare exit handler for sqlexception begin rollback; resignal; end;

    set p_id_ingreso = null;
    drop temporary table if exists tmp_lineas_ingreso;

    if not fn_usuario_rol_activo(p_id_usuario, 'OPERADOR,ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Usuario sin permiso para registrar ingresos';
    end if;

    select id_persona into v_persona
      from usuarios
     where id_usuario = p_id_usuario
       and activo = true;

    if p_id_persona is null or v_persona is null or v_persona <> p_id_persona then
        signal sqlstate '45000' set message_text = 'La persona de la sesion no corresponde al usuario';
    end if;

    select estado into v_estado_solicitud
      from solicitudes_compra
     where id_solicitud_compra = p_id_solicitud;

    if v_estado_solicitud is null then
        signal sqlstate '45000' set message_text = 'No existe la solicitud indicada; no se puede ingresar sin solicitud';
    end if;
    if v_estado_solicitud = 'CANCELADA' then
        signal sqlstate '45000' set message_text = 'La solicitud esta cancelada';
    end if;

    if p_lineas_json is null then
        signal sqlstate '45000' set message_text = 'El ingreso no tiene lineas';
    end if;
    if json_valid(p_lineas_json) = 0 or json_type(p_lineas_json) <> 'ARRAY' then
        signal sqlstate '45000' set message_text = 'Las lineas del ingreso no son un arreglo JSON valido';
    end if;

    create temporary table tmp_lineas_ingreso (
        id_detalle_solicitud int unsigned null,
        id_material varchar(30) not null,
        cantidad int not null,
        estado_material varchar(25) not null,
        observaciones varchar(255) null,
        material_adicional int not null default 0
    ) engine = memory;

    insert into tmp_lineas_ingreso (
        id_detalle_solicitud, id_material, cantidad, estado_material, observaciones, material_adicional
    )
    select jt.id_detalle_solicitud, jt.id_material, jt.cantidad, jt.estado_material,
           jt.observaciones, coalesce(jt.material_adicional, 0)
      from json_table(p_lineas_json, '$[*]' columns (
          id_detalle_solicitud int unsigned  path '$.id_detalle_solicitud',
          id_material          varchar(30)   path '$.id_material',
          cantidad             int           path '$.cantidad',
          estado_material      varchar(25)   path '$.estado_material',
          observaciones        varchar(255)  path '$.observaciones',
          material_adicional   int           path '$.material_adicional'
      )) as jt;

    select count(*) into v_lineas from tmp_lineas_ingreso;
    if v_lineas = 0 then
        signal sqlstate '45000' set message_text = 'El ingreso no tiene lineas';
    end if;

    select count(*) into v_invalidas
      from tmp_lineas_ingreso
     where id_material is null or char_length(trim(id_material)) = 0
        or cantidad is null or cantidad <= 0
        or estado_material not in ('BUEN_ESTADO', 'MAL_ESTADO', 'NO_ES_LO_SOLICITADO')
        or material_adicional not in (0, 1);
    if v_invalidas > 0 then
        signal sqlstate '45000' set message_text = 'Hay lineas con material, cantidad o estado invalido';
    end if;

    if exists (select 1 from tmp_lineas_ingreso
                where material_adicional = 0 and id_detalle_solicitud is null) then
        signal sqlstate '45000' set message_text = 'La linea normal debe indicar la linea de la solicitud';
    end if;

    if exists (select 1 from tmp_lineas_ingreso
                where material_adicional = 1 and id_detalle_solicitud is not null) then
        signal sqlstate '45000' set message_text = 'El material adicional no debe apuntar a una linea de solicitud';
    end if;

    if exists (select 1 from tmp_lineas_ingreso
                where material_adicional = 0 and estado_material = 'NO_ES_LO_SOLICITADO') then
        signal sqlstate '45000' set message_text = 'NO_ES_LO_SOLICITADO solo aplica a material adicional';
    end if;

    if exists (select 1 from tmp_lineas_ingreso t
                left join materiales m on m.id_material = t.id_material
                where m.id_material is null or coalesce(m.activo, false) = false) then
        signal sqlstate '45000' set message_text = 'Hay materiales inexistentes o inactivos';
    end if;

    if exists (select 1 from tmp_lineas_ingreso
                group by id_material, estado_material having count(*) > 1) then
        signal sqlstate '45000' set message_text = 'No se puede repetir material y estado en el mismo ingreso';
    end if;

    if exists (
        select 1
          from tmp_lineas_ingreso t
          left join detalle_solicitud_compra ds
            on ds.id_detalle_solicitud = t.id_detalle_solicitud
           and ds.id_solicitud_compra = p_id_solicitud
         where t.material_adicional = 0
           and (ds.id_detalle_solicitud is null or ds.id_material <> t.id_material)
    ) then
        signal sqlstate '45000' set message_text = 'Una linea no pertenece a la solicitud o el material no coincide';
    end if;

    if exists (
        select 1
          from tmp_lineas_ingreso t
          join detalle_solicitud_compra ds on ds.id_detalle_solicitud = t.id_detalle_solicitud
         where t.material_adicional = 0
           and t.cantidad + coalesce((select sum(di.cantidad)
                                        from detalle_ingreso di
                                       where di.id_detalle_solicitud = t.id_detalle_solicitud), 0)
               > ds.cantidad_solicitada
    ) then
        signal sqlstate '45000' set message_text = 'La recepcion supera lo solicitado; use material adicional';
    end if;

    start transaction;
    insert into ingresos (id_solicitud_compra, id_usuario, id_persona, observaciones)
    values (p_id_solicitud, p_id_usuario, p_id_persona, nullif(trim(p_observaciones), ''));
    set v_id_ingreso = last_insert_id();

    open c_lineas;
    loop_lineas: loop
        fetch c_lineas into v_id_detalle_sol, v_id_material, v_cantidad,
                             v_estado_material, v_observaciones, v_adicional;
        if v_done = 1 then
            leave loop_lineas;
        end if;

        insert into detalle_ingreso (
            id_ingreso, id_detalle_solicitud, id_material, cantidad,
            estado_material, material_adicional, observaciones
        ) values (
            v_id_ingreso, v_id_detalle_sol, v_id_material, v_cantidad,
            v_estado_material, v_adicional, nullif(trim(v_observaciones), '')
        );
        set v_id_detalle_ingreso = last_insert_id();

        if v_estado_material = 'BUEN_ESTADO' then
            select cantidad_material into v_stock
              from materiales
             where id_material = v_id_material
             for update;

            insert into kardex (
                id_material, id_usuario, id_persona, id_detalle_visita,
                id_detalle_ingreso, id_devolucion, tipo_movimiento,
                cantidad_movimiento, stock_anterior, stock_posterior, motivo
            ) values (
                v_id_material, p_id_usuario, p_id_persona, null,
                v_id_detalle_ingreso, null, 'INGRESO',
                v_cantidad, v_stock, v_stock + v_cantidad,
                concat('Ingreso por solicitud ', p_id_solicitud)
            );

            update materiales
               set cantidad_material = v_stock + v_cantidad
             where id_material = v_id_material;
        end if;
    end loop;
    close c_lineas;

    select count(*) into v_pendientes
      from detalle_solicitud_compra ds
     where ds.id_solicitud_compra = p_id_solicitud
       and (select coalesce(sum(di.cantidad), 0)
              from detalle_ingreso di
             where di.id_detalle_solicitud = ds.id_detalle_solicitud) < ds.cantidad_solicitada;

    select count(*) into v_recibidas
      from detalle_ingreso di
      join detalle_solicitud_compra ds on ds.id_detalle_solicitud = di.id_detalle_solicitud
     where ds.id_solicitud_compra = p_id_solicitud;

    if v_pendientes = 0 then
        update solicitudes_compra set estado = 'RECIBIDA' where id_solicitud_compra = p_id_solicitud;
    elseif v_recibidas > 0 then
        update solicitudes_compra set estado = 'RECIBIDA_PARCIAL' where id_solicitud_compra = p_id_solicitud;
    else
        update solicitudes_compra set estado = 'SOLICITADA' where id_solicitud_compra = p_id_solicitud;
    end if;

    commit;
    set p_id_ingreso = v_id_ingreso;
    drop temporary table if exists tmp_lineas_ingreso;
end$$
delimiter ;

drop procedure if exists sp_listar_ingresos;
delimiter $$
create procedure sp_listar_ingresos(in p_id_usuario int unsigned)
main: begin
    if not fn_usuario_rol_activo(p_id_usuario, 'OPERADOR,ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Usuario sin permiso para listar ingresos';
    end if;

    select i.id_ingreso, i.id_solicitud_compra, i.fecha_ingreso,
           i.id_usuario, u.usuario, i.id_persona, p.nombre_completo,
           i.observaciones, s.id_proveedor, pr.nombre as proveedor, s.solicitado_a,
           (select count(*) from detalle_ingreso di where di.id_ingreso = i.id_ingreso) as lineas,
           (select coalesce(sum(di.cantidad), 0)
              from detalle_ingreso di where di.id_ingreso = i.id_ingreso) as total_recibido
      from ingresos i
      join usuarios u on u.id_usuario = i.id_usuario
      join personal_atencion p on p.id_persona = i.id_persona
      join solicitudes_compra s on s.id_solicitud_compra = i.id_solicitud_compra
      left join proveedores pr on pr.id_proveedor = s.id_proveedor
     order by i.fecha_ingreso desc, i.id_ingreso desc;
end$$
delimiter ;

drop procedure if exists sp_listar_detalle_ingreso;
delimiter $$
create procedure sp_listar_detalle_ingreso(
    in p_id_usuario int unsigned,
    in p_id_ingreso int unsigned
)
main: begin
    if not fn_usuario_rol_activo(p_id_usuario, 'OPERADOR,ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Usuario sin permiso para ver el ingreso';
    end if;

    select di.id_detalle_ingreso, di.id_ingreso, di.id_detalle_solicitud,
           di.id_material, m.nombre_material, di.cantidad, di.estado_material,
           di.material_adicional, di.observaciones,
           coalesce((select sum(dp.cantidad)
                       from devoluciones_proveedor dp
                      where dp.id_detalle_ingreso = di.id_detalle_ingreso), 0) as cantidad_devuelta,
           di.cantidad - coalesce((select sum(dp.cantidad)
                                     from devoluciones_proveedor dp
                                    where dp.id_detalle_ingreso = di.id_detalle_ingreso), 0) as cantidad_disponible_devolver
      from detalle_ingreso di
      join materiales m on m.id_material = di.id_material
     where di.id_ingreso = p_id_ingreso
     order by di.id_detalle_ingreso;
end$$
delimiter ;

-- ============================================================
-- Devoluciones a proveedor
-- ============================================================
drop procedure if exists sp_registrar_devolucion_proveedor;
delimiter $$
create procedure sp_registrar_devolucion_proveedor(
    in  p_id_usuario int unsigned,
    in  p_id_persona int unsigned,
    in  p_id_detalle_ingreso int unsigned,
    in  p_cantidad int,
    in  p_motivo varchar(255),
    out p_id_devolucion int unsigned
)
main: begin
    declare v_persona int unsigned;
    declare v_id_material varchar(30);
    declare v_cantidad_ingreso int unsigned;
    declare v_estado_material varchar(25);
    declare v_id_solicitud int unsigned;
    declare v_id_proveedor int unsigned;
    declare v_proveedor_nombre varchar(100);
    declare v_ya int unsigned;
    declare v_stock int unsigned;
    declare v_id_devolucion int unsigned;
    declare exit handler for sqlexception begin rollback; resignal; end;

    set p_id_devolucion = null;

    if not fn_usuario_rol_activo(p_id_usuario, 'OPERADOR,ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Usuario sin permiso para registrar devoluciones';
    end if;

    select id_persona into v_persona
      from usuarios
     where id_usuario = p_id_usuario
       and activo = true;

    if p_id_persona is null or v_persona is null or v_persona <> p_id_persona then
        signal sqlstate '45000' set message_text = 'La persona de la sesion no corresponde al usuario';
    end if;

    select di.id_material, di.cantidad, di.estado_material,
           i.id_solicitud_compra, s.id_proveedor,
           coalesce(pr.nombre, s.solicitado_a, 'SIN PROVEEDOR')
      into v_id_material, v_cantidad_ingreso, v_estado_material,
           v_id_solicitud, v_id_proveedor, v_proveedor_nombre
      from detalle_ingreso di
      join ingresos i on i.id_ingreso = di.id_ingreso
      join solicitudes_compra s on s.id_solicitud_compra = i.id_solicitud_compra
      left join proveedores pr on pr.id_proveedor = s.id_proveedor
     where di.id_detalle_ingreso = p_id_detalle_ingreso;

    if v_id_material is null then
        signal sqlstate '45000' set message_text = 'La linea de ingreso no existe';
    end if;

    if p_cantidad is null or p_cantidad <= 0 then
        signal sqlstate '45000' set message_text = 'La cantidad a devolver debe ser mayor que cero';
    end if;

    if p_motivo is null or char_length(trim(p_motivo)) = 0 then
        signal sqlstate '45000' set message_text = 'El motivo de la devolucion es obligatorio';
    end if;

    select coalesce(sum(cantidad), 0) into v_ya
      from devoluciones_proveedor
     where id_detalle_ingreso = p_id_detalle_ingreso;

    if p_cantidad > v_cantidad_ingreso - v_ya then
        signal sqlstate '45000' set message_text = 'La devolucion supera la cantidad disponible de la linea';
    end if;

    start transaction;
    insert into devoluciones_proveedor (
        id_usuario, id_persona, id_proveedor, proveedor,
        id_detalle_ingreso, cantidad, motivo
    ) values (
        p_id_usuario, p_id_persona, v_id_proveedor, v_proveedor_nombre,
        p_id_detalle_ingreso, p_cantidad, trim(p_motivo)
    );
    set v_id_devolucion = last_insert_id();

    if v_estado_material = 'BUEN_ESTADO' then
        select cantidad_material into v_stock
          from materiales
         where id_material = v_id_material
         for update;

        if v_stock < p_cantidad then
            signal sqlstate '45000' set message_text = 'No hay stock suficiente para devolver al proveedor';
        end if;

        insert into kardex (
            id_material, id_usuario, id_persona, id_detalle_visita,
            id_devolucion, tipo_movimiento,
            cantidad_movimiento, stock_anterior, stock_posterior, motivo
        ) values (
            v_id_material, p_id_usuario, p_id_persona, null,
            v_id_devolucion, 'DEVOLUCION_PROVEEDOR',
            -p_cantidad, v_stock, v_stock - p_cantidad,
            concat('Devolucion a proveedor: ', trim(p_motivo))
        );

        update materiales
           set cantidad_material = v_stock - p_cantidad
         where id_material = v_id_material;
    end if;

    commit;
    set p_id_devolucion = v_id_devolucion;
end$$
delimiter ;

drop procedure if exists sp_listar_devoluciones_proveedor;
delimiter $$
create procedure sp_listar_devoluciones_proveedor(in p_id_usuario int unsigned)
main: begin
    if not fn_usuario_rol_activo(p_id_usuario, 'OPERADOR,ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Usuario sin permiso para listar devoluciones';
    end if;

    select dp.id_devolucion, dp.fecha_devolucion,
           dp.id_usuario, u.usuario, dp.id_persona, p.nombre_completo,
           dp.id_proveedor, pr.nombre as proveedor, dp.proveedor as proveedor_texto,
           dp.id_detalle_ingreso, di.id_material, m.nombre_material,
           dp.cantidad, dp.motivo
      from devoluciones_proveedor dp
      join usuarios u on u.id_usuario = dp.id_usuario
      join personal_atencion p on p.id_persona = dp.id_persona
      left join proveedores pr on pr.id_proveedor = dp.id_proveedor
      join detalle_ingreso di on di.id_detalle_ingreso = dp.id_detalle_ingreso
      join materiales m on m.id_material = di.id_material
     order by dp.fecha_devolucion desc, dp.id_devolucion desc;
end$$
delimiter ;
