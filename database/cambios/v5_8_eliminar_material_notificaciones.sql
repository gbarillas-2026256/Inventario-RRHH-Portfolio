-- ============================================================
-- v5_8_eliminar_material_notificaciones.sql
-- Eliminacion fisica de materiales sin historial y notificaciones
-- auditadas para ENCARGADO y DESARROLLADOR.
--
-- Reglas:
--   * Solo ENCARGADO o DESARROLLADOR puede eliminar materiales.
--   * Solo se elimina un material sin stock, sin movimientos de kardex
--     y sin referencias en visitas, solicitudes de compra o ingresos.
--   * Al eliminar se crean DOS notificaciones (una por rol destinatario)
--     con snapshot de quien elimino, rol, fecha/hora, material y codigo.
--   * Cada rol puede marcar su notificacion como leida y ocultarla del
--     panel. El registro queda como auditoria (eliminado = true).
--
-- Se ejecuta sobre la base activa seleccionada. Despues reaplicar
-- 07_permisos_plantilla.sql para conceder los cuatro procedimientos
-- nuevos a rol_inventario_administracion.
-- ============================================================

-- ---------- Tabla de notificaciones ----------
create table if not exists notificaciones_sistema (
    id_notificacion            int unsigned  not null auto_increment,
    tipo                       varchar(30)   not null,
    id_usuario_elimino         int unsigned  not null,
    usuario_elimino            varchar(25)   not null,
    rol_usuario_elimino        varchar(15)   not null,
    id_persona_elimino         int unsigned  not null,
    nombre_persona_elimino     varchar(100)  not null,
    id_material_eliminado      varchar(30)   not null,
    nombre_material_eliminado  varchar(100)  not null,
    detalle                    varchar(500)  not null,
    destinatario_rol           varchar(15)   not null,
    fecha_evento               datetime      not null default current_timestamp,
    leido                      boolean       not null default false,
    fecha_lectura              datetime      null,
    eliminado                  boolean       not null default false,
    constraint pk_notificaciones_sistema primary key (id_notificacion),
    constraint fk_notificaciones_sistema_usuario
        foreign key (id_usuario_elimino) references usuarios (id_usuario),
    constraint fk_notificaciones_sistema_persona
        foreign key (id_persona_elimino) references personal_atencion (id_persona),
    constraint ck_notificaciones_sistema_tipo
        check (tipo in ('ELIMINACION_MATERIAL')),
    constraint ck_notificaciones_sistema_rol_emisor
        check (rol_usuario_elimino in ('ENCARGADO', 'DESARROLLADOR')),
    constraint ck_notificaciones_sistema_destino
        check (destinatario_rol in ('ENCARGADO', 'DESARROLLADOR')),
    constraint ck_notificaciones_sistema_detalle
        check (char_length(trim(detalle)) > 0),
    index idx_notificaciones_sistema_destino (destinatario_rol, eliminado, fecha_evento),
    index idx_notificaciones_sistema_material (id_material_eliminado)
);

drop procedure if exists sp_eliminar_material;
drop procedure if exists sp_listar_notificaciones;
drop procedure if exists sp_marcar_notificacion_leida;
drop procedure if exists sp_eliminar_notificacion;

delimiter $$

-- 1. Eliminacion fisica de un material sin historial.
create procedure sp_eliminar_material(
    in p_id_usuario  int unsigned,
    in p_id_persona  int unsigned,
    in p_id_material varchar(30)
)
main: begin
    declare v_activo_usuario boolean;
    declare v_rol_usuario varchar(15);
    declare v_persona_usuario int unsigned;
    declare v_usuario varchar(25);
    declare v_activo_persona boolean;
    declare v_nombre_persona varchar(100);
    declare v_nombre_material varchar(100);
    declare v_stock int unsigned;
    declare v_kardex int unsigned;
    declare v_visitas int unsigned;
    declare v_compras int unsigned;
    declare v_ingresos int unsigned;
    declare v_fecha datetime;
    declare v_detalle varchar(500);

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    if p_id_usuario is null or p_id_persona is null
       or p_id_material is null or char_length(trim(p_id_material)) = 0 then
        signal sqlstate '45000' set message_text = 'Datos inválidos para eliminar material';
    end if;

    start transaction;

    -- Validar usuario, rol y persona de la sesion.
    select max(activo), max(rol), max(id_persona), max(usuario)
      into v_activo_usuario, v_rol_usuario, v_persona_usuario, v_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario no existe o está inactivo';
    end if;

    if v_rol_usuario not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Solo ENCARGADO o DESARROLLADOR puede eliminar materiales';
    end if;

    if v_persona_usuario is null or v_persona_usuario <> p_id_persona then
        signal sqlstate '45000' set message_text = 'El usuario no corresponde a la persona de la sesión';
    end if;

    select max(activo), max(nombre_completo)
      into v_activo_persona, v_nombre_persona
      from personal_atencion
     where id_persona = p_id_persona;

    if v_activo_persona is null or v_activo_persona <> true then
        signal sqlstate '45000' set message_text = 'La persona responsable no existe o está inactiva';
    end if;

    -- Bloquear el material antes de revisar referencias.
    select nombre_material, cantidad_material
      into v_nombre_material, v_stock
      from materiales
     where id_material = trim(p_id_material)
       for update;

    if v_nombre_material is null then
        signal sqlstate '45000' set message_text = 'El material especificado no existe';
    end if;

    if v_stock > 0 then
        signal sqlstate '45000' set message_text = 'No se puede eliminar: el material tiene stock registrado. Use Desactivar para conservar el historial.';
    end if;

    select count(*) into v_kardex
      from kardex
     where id_material = trim(p_id_material);

    if v_kardex > 0 then
        signal sqlstate '45000' set message_text = 'No se puede eliminar: el material tiene movimientos registrados en el kardex. Use Desactivar para conservar el historial.';
    end if;

    select count(*) into v_visitas
      from detalle_visita
     where id_material = trim(p_id_material);

    if v_visitas > 0 then
        signal sqlstate '45000' set message_text = 'No se puede eliminar: el material tiene visitas registradas. Use Desactivar para conservar el historial.';
    end if;

    select count(*) into v_compras
      from detalle_solicitud_compra
     where id_material = trim(p_id_material);

    if v_compras > 0 then
        signal sqlstate '45000' set message_text = 'No se puede eliminar: el material tiene solicitudes de compra registradas. Use Desactivar para conservar el historial.';
    end if;

    select count(*) into v_ingresos
      from detalle_ingreso
     where id_material = trim(p_id_material);

    if v_ingresos > 0 then
        signal sqlstate '45000' set message_text = 'No se puede eliminar: el material tiene ingresos registrados. Use Desactivar para conservar el historial.';
    end if;

    delete from materiales
     where id_material = trim(p_id_material);

    set v_fecha = current_timestamp;
    set v_detalle = concat(
        'El usuario ', v_usuario,
        ' (', v_nombre_persona, ', rol ', v_rol_usuario, ')',
        ' eliminó el material "', v_nombre_material,
        '" con código ', trim(p_id_material),
        ' del catálogo. Fecha y hora: ',
        date_format(v_fecha, '%d/%m/%Y %H:%i:%s'), '.'
    );

    insert into notificaciones_sistema
        (tipo, id_usuario_elimino, usuario_elimino, rol_usuario_elimino,
         id_persona_elimino, nombre_persona_elimino,
         id_material_eliminado, nombre_material_eliminado,
         detalle, destinatario_rol, fecha_evento)
    values
        ('ELIMINACION_MATERIAL', p_id_usuario, v_usuario, v_rol_usuario,
         p_id_persona, v_nombre_persona,
         trim(p_id_material), v_nombre_material,
         v_detalle, 'ENCARGADO', v_fecha),
        ('ELIMINACION_MATERIAL', p_id_usuario, v_usuario, v_rol_usuario,
         p_id_persona, v_nombre_persona,
         trim(p_id_material), v_nombre_material,
         v_detalle, 'DESARROLLADOR', v_fecha);

    commit;
end$$

-- 2. Listar las notificaciones vigentes del rol del usuario.
create procedure sp_listar_notificaciones(
    in p_id_usuario int unsigned
)
main: begin
    declare v_activo_usuario boolean;
    declare v_rol_usuario varchar(15);

    if p_id_usuario is null then
        signal sqlstate '45000' set message_text = 'Datos inválidos para listar notificaciones';
    end if;

    select max(activo), max(rol)
      into v_activo_usuario, v_rol_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario no existe o está inactivo';
    end if;

    if v_rol_usuario not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Solo ENCARGADO o DESARROLLADOR puede ver las notificaciones';
    end if;

    select id_notificacion, tipo,
           id_usuario_elimino, usuario_elimino, rol_usuario_elimino,
           id_persona_elimino, nombre_persona_elimino,
           id_material_eliminado, nombre_material_eliminado,
           detalle, fecha_evento, leido, fecha_lectura
      from notificaciones_sistema
     where destinatario_rol = v_rol_usuario
       and eliminado = false
     order by fecha_evento desc, id_notificacion desc;
end$$

-- 3. Marcar como leida una notificacion del propio rol.
create procedure sp_marcar_notificacion_leida(
    in p_id_usuario      int unsigned,
    in p_id_notificacion int unsigned
)
main: begin
    declare v_activo_usuario boolean;
    declare v_rol_usuario varchar(15);
    declare v_id_notificacion int unsigned;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    if p_id_usuario is null or p_id_notificacion is null then
        signal sqlstate '45000' set message_text = 'Datos inválidos para marcar la notificación';
    end if;

    start transaction;

    select max(activo), max(rol)
      into v_activo_usuario, v_rol_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario no existe o está inactivo';
    end if;

    if v_rol_usuario not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Solo ENCARGADO o DESARROLLADOR puede marcar notificaciones';
    end if;

    select id_notificacion
      into v_id_notificacion
      from notificaciones_sistema
     where id_notificacion = p_id_notificacion
       and destinatario_rol = v_rol_usuario
       and eliminado = false
       for update;

    if v_id_notificacion is null then
        signal sqlstate '45000' set message_text = 'La notificación no existe, ya fue eliminada o no pertenece a su rol';
    end if;

    update notificaciones_sistema
       set leido = true,
           fecha_lectura = coalesce(fecha_lectura, current_timestamp)
     where id_notificacion = p_id_notificacion
       and destinatario_rol = v_rol_usuario
       and eliminado = false;

    commit;
end$$

-- 4. Ocultar una notificacion revisada, conservando la auditoria.
create procedure sp_eliminar_notificacion(
    in p_id_usuario      int unsigned,
    in p_id_notificacion int unsigned
)
main: begin
    declare v_activo_usuario boolean;
    declare v_rol_usuario varchar(15);
    declare v_id_notificacion int unsigned;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    if p_id_usuario is null or p_id_notificacion is null then
        signal sqlstate '45000' set message_text = 'Datos inválidos para eliminar la notificación';
    end if;

    start transaction;

    select max(activo), max(rol)
      into v_activo_usuario, v_rol_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario no existe o está inactivo';
    end if;

    if v_rol_usuario not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Solo ENCARGADO o DESARROLLADOR puede eliminar notificaciones';
    end if;

    select id_notificacion
      into v_id_notificacion
      from notificaciones_sistema
     where id_notificacion = p_id_notificacion
       and destinatario_rol = v_rol_usuario
       and eliminado = false
       for update;

    if v_id_notificacion is null then
        signal sqlstate '45000' set message_text = 'La notificación no existe, ya fue eliminada o no pertenece a su rol';
    end if;

    update notificaciones_sistema
       set eliminado = true
     where id_notificacion = p_id_notificacion
       and destinatario_rol = v_rol_usuario
       and eliminado = false;

    commit;
end$$

delimiter ;
