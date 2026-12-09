-- ============================================================
-- cambios/v4_1_firma_y_usuario_persona.sql
-- ACTUALIZA UNA BASE v4 YA CARGADA a la v4.1, sin borrar nada (solo ALTER, CREATE y datos nuevos vacios).
--   [F1] usuarios.id_persona  (un usuario por persona)
--   [F2] visita_documento + 2 triggers de inmutabilidad + vista v_visitas_pendientes_firma
-- Para una base NUEVA no se usa: los scripts 01 a 06 ya traen la v4.1.
-- SE EJECUTA UNA SOLA VEZ. Si se repite, MySQL falla con error 1060 (columna ya existe) o 1050 (tabla ya existe):
-- eso significa que ya estaba aplicada y no se rompe nada.
-- Antes de ejecutar: respaldo con mysqldump (ver docs/CAMBIOS_V4_1.md).
-- ============================================================

use inventario_recursos_humanos_in4av;

-- ---------- [F1] usuarios.id_persona ----------
alter table usuarios
    add column id_persona int unsigned null after nombre_completo,
    add constraint uq_usuarios_persona unique (id_persona),
    add constraint fk_usuarios_persona foreign key (id_persona) references personal_atencion (id_persona);

-- ---------- [F2] visita_documento ----------
create table visita_documento (
    id_documento   int unsigned  not null auto_increment,
    id_visita      int unsigned  not null,
    nombre_archivo varchar(120)  not null,
    tipo_mime      varchar(20)   not null,
    tamano_bytes   int unsigned  not null,
    hash_sha256    char(64)      not null,
    imagen         mediumblob    not null,
    fecha_subida   datetime      not null default current_timestamp,
    id_usuario     int unsigned  not null,
    id_persona     int unsigned  not null,
    constraint pk_visita_documento primary key (id_documento)
);

alter table visita_documento
    add constraint fk_visita_documento_visita  foreign key (id_visita)  references visitas (id_visita),
    add constraint fk_visita_documento_usuario foreign key (id_usuario) references usuarios (id_usuario),
    add constraint fk_visita_documento_persona foreign key (id_persona) references personal_atencion (id_persona),
    add constraint ck_visita_documento_nombre  check (char_length(trim(nombre_archivo)) > 0),
    add constraint ck_visita_documento_mime    check (tipo_mime in ('image/jpeg', 'image/png')),
    add constraint ck_visita_documento_tamano  check (tamano_bytes between 1 and 2097152),
    add constraint ck_visita_documento_real    check (octet_length(imagen) = tamano_bytes),
    add constraint ck_visita_documento_hash    check (hash_sha256 regexp '^[0-9a-f]{64}$'),
    add constraint ck_visita_documento_formato check (
           (tipo_mime = 'image/png'  and left(imagen, 8) = 0x89504E470D0A1A0A)
        or (tipo_mime = 'image/jpeg' and left(imagen, 3) = 0xFFD8FF)),
    add index idx_visita_documento_visita (id_visita, id_documento);

create trigger trg_visita_documento_bu before update on visita_documento for each row
    signal sqlstate '45000' set message_text = 'visita_documento es inmutable: una firma equivocada se corrige subiendo otra imagen';
create trigger trg_visita_documento_bd before delete on visita_documento for each row
    signal sqlstate '45000' set message_text = 'visita_documento es inmutable: una firma equivocada se corrige subiendo otra imagen';

create view v_visitas_pendientes_firma as
select v.id_visita, v.fecha_visita, v.empleado_id,
       v.nombre_1, v.nombre_2, v.apellido_1, v.apellido_2, v.id_persona as id_persona_atendio
  from visitas v
 where not exists (select 1 from visita_documento d where d.id_visita = v.id_visita);

-- ---------- VERIFICACION (debe dar 16 tablas, 23 triggers, 4 vistas) ----------
select (select count(*) from information_schema.tables   where table_schema = 'inventario_recursos_humanos_in4av' and table_type = 'BASE TABLE') as tablas,
       (select count(*) from information_schema.triggers where trigger_schema = 'inventario_recursos_humanos_in4av')                              as triggers,
       (select count(*) from information_schema.views    where table_schema = 'inventario_recursos_humanos_in4av')                              as vistas;
