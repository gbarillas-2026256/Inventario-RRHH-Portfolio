-- ============================================================
-- v5_5_bitacora_y_extravio.sql
-- Bitacora global de auditoria y consulta de EXTRAVIO.
--
-- La bitacora es inmutable: los triggers BU/BD impiden UPDATE y DELETE.
-- Los triggers AI registran compras, ingresos, devoluciones, proveedores,
-- documentos y cada EXTRAVIO. El stock de EXTRAVIO ya lo mueve
-- 08_procedimientos_operacion.sql; aqui solo se agrega la auditoria.
--
-- Se ejecuta sobre la base activa. Despues hay que reaplicar 07_permisos_plantilla.sql.
-- ============================================================

create table if not exists bitacora (
    id_bitacora   bigint unsigned not null auto_increment,
    fecha         datetime        not null default current_timestamp,
    id_usuario    int unsigned    not null,
    id_persona    int unsigned    null,
    modulo        varchar(30)     not null,
    accion        varchar(40)     not null,
    entidad       varchar(40)     not null,
    id_entidad    varchar(40)     null,
    detalle       varchar(1000)   null,
    resultado     varchar(20)     not null default 'OK',
    primary key (id_bitacora),
    key ix_bitacora_fecha (fecha),
    key ix_bitacora_modulo (modulo),
    key ix_bitacora_usuario (id_usuario),
    key ix_bitacora_entidad (entidad, id_entidad),
    constraint fk_bitacora_usuario foreign key (id_usuario) references usuarios (id_usuario),
    constraint fk_bitacora_persona foreign key (id_persona) references personal_atencion (id_persona)
) engine = innodb;

-- ---------- Inmutabilidad ----------
drop trigger if exists trg_bitacora_bu;
delimiter $$
create trigger trg_bitacora_bu before update on bitacora
for each row
begin
    signal sqlstate '45000' set message_text = 'La bitacora es inmutable: no se puede modificar';
end$$
delimiter ;

drop trigger if exists trg_bitacora_bd;
delimiter $$
create trigger trg_bitacora_bd before delete on bitacora
for each row
begin
    signal sqlstate '45000' set message_text = 'La bitacora es inmutable: no se puede eliminar';
end$$
delimiter ;

-- ---------- Registro automatico ----------
drop trigger if exists trg_proveedores_ai_bitacora;
delimiter $$
create trigger trg_proveedores_ai_bitacora after insert on proveedores
for each row
begin
    insert into bitacora (id_usuario, id_persona, modulo, accion, entidad, id_entidad, detalle)
    values (new.id_usuario_creacion, new.id_persona_creacion, 'COMPRAS', 'CREAR_PROVEEDOR',
            'proveedores', new.id_proveedor,
            concat('nombre=', new.nombre, '; activo=', new.activo));
end$$
delimiter ;

drop trigger if exists trg_solicitudes_compra_ai_bitacora;
delimiter $$
create trigger trg_solicitudes_compra_ai_bitacora after insert on solicitudes_compra
for each row
begin
    insert into bitacora (id_usuario, id_persona, modulo, accion, entidad, id_entidad, detalle)
    values (new.id_usuario, new.id_persona, 'COMPRAS', 'CREAR_SOLICITUD',
            'solicitudes_compra', new.id_solicitud_compra,
            concat('proveedor=', coalesce(new.id_proveedor, 0),
                   '; solicitado=', new.solicitado,
                   '; estado=', new.estado));
end$$
delimiter ;

drop trigger if exists trg_solicitud_documento_ai_bitacora;
delimiter $$
create trigger trg_solicitud_documento_ai_bitacora after insert on solicitud_documento
for each row
begin
    insert into bitacora (id_usuario, id_persona, modulo, accion, entidad, id_entidad, detalle)
    values (new.id_usuario, new.id_persona, 'COMPRAS', 'ADJUNTAR_DOCUMENTO',
            'solicitud_documento', new.id_documento,
            concat('solicitud=', new.id_solicitud_compra,
                   '; tipo=', new.tipo_documento,
                   '; archivo=', new.nombre_archivo,
                   '; sha256=', new.hash_sha256));
end$$
delimiter ;

drop trigger if exists trg_ingresos_ai_bitacora;
delimiter $$
create trigger trg_ingresos_ai_bitacora after insert on ingresos
for each row
begin
    insert into bitacora (id_usuario, id_persona, modulo, accion, entidad, id_entidad, detalle)
    values (new.id_usuario, new.id_persona, 'COMPRAS', 'REGISTRAR_INGRESO',
            'ingresos', new.id_ingreso,
            concat('solicitud=', new.id_solicitud_compra));
end$$
delimiter ;

drop trigger if exists trg_devoluciones_proveedor_ai_bitacora;
delimiter $$
create trigger trg_devoluciones_proveedor_ai_bitacora after insert on devoluciones_proveedor
for each row
begin
    insert into bitacora (id_usuario, id_persona, modulo, accion, entidad, id_entidad, detalle)
    values (new.id_usuario, new.id_persona, 'COMPRAS', 'DEVOLUCION_PROVEEDOR',
            'devoluciones_proveedor', new.id_devolucion,
            concat('linea_ingreso=', new.id_detalle_ingreso,
                   '; cantidad=', new.cantidad,
                   '; proveedor=', new.proveedor));
end$$
delimiter ;

-- Cada EXTRAVIO queda auditado con el usuario/persona de la visita.
drop trigger if exists trg_detalle_visita_ai_bitacora_extravio;
delimiter $$
create trigger trg_detalle_visita_ai_bitacora_extravio after insert on detalle_visita
for each row
begin
    declare v_id_usuario int unsigned;
    declare v_id_persona int unsigned;
    declare v_empleado varchar(20);

    if new.tipo_movimiento = 'EXTRAVIO' then
        select id_usuario, id_persona, empleado_id
          into v_id_usuario, v_id_persona, v_empleado
          from visitas
         where id_visita = new.id_visita;

        insert into bitacora (id_usuario, id_persona, modulo, accion, entidad, id_entidad, detalle)
        values (v_id_usuario, v_id_persona, 'INVENTARIO', 'EXTRAVIO',
                'detalle_visita', new.id_detalle,
                concat('visita=', new.id_visita,
                       '; empleado=', v_empleado,
                       '; material=', new.id_material,
                       '; cantidad=', new.cantidad,
                       '; denuncia=', new.numero_denuncia));
    end if;
end$$
delimiter ;

-- ============================================================
-- Consultas de auditoria
-- ============================================================
drop procedure if exists sp_listar_bitacora;
delimiter $$
create procedure sp_listar_bitacora(
    in p_id_usuario int unsigned,
    in p_modulo varchar(30),
    in p_desde date,
    in p_hasta date
)
main: begin
    if not fn_usuario_rol_activo(p_id_usuario, 'ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Solo ENCARGADO o DESARROLLADOR puede ver la bitacora';
    end if;

    select b.id_bitacora, b.fecha,
           b.id_usuario, u.usuario,
           b.id_persona, p.nombre_completo,
           b.modulo, b.accion, b.entidad, b.id_entidad, b.detalle, b.resultado
      from bitacora b
      join usuarios u on u.id_usuario = b.id_usuario
      left join personal_atencion p on p.id_persona = b.id_persona
     where (p_modulo is null or trim(p_modulo) = '' or b.modulo = p_modulo)
       and (p_desde is null or b.fecha >= p_desde)
       and (p_hasta is null or b.fecha < date_add(p_hasta, interval 1 day))
     order by b.fecha desc, b.id_bitacora desc
     limit 500;
end$$
delimiter ;

drop procedure if exists sp_listar_extravios;
delimiter $$
create procedure sp_listar_extravios(
    in p_id_usuario int unsigned,
    in p_desde date,
    in p_hasta date
)
main: begin
    if not fn_usuario_rol_activo(p_id_usuario, 'OPERADOR,ENCARGADO,DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Usuario sin permiso para ver extravios';
    end if;

    select dv.id_detalle, v.id_visita, v.fecha_visita, v.empleado_id,
           concat_ws(' ', v.nombre_1, v.nombre_2, v.apellido_1, v.apellido_2) as empleado,
           dv.id_material, m.nombre_material, dv.cantidad,
           dv.numero_denuncia, dv.observaciones,
           v.id_usuario, u.usuario, v.id_persona, p.nombre_completo
      from detalle_visita dv
      join visitas v on v.id_visita = dv.id_visita
      join materiales m on m.id_material = dv.id_material
      join usuarios u on u.id_usuario = v.id_usuario
      join personal_atencion p on p.id_persona = v.id_persona
     where dv.tipo_movimiento = 'EXTRAVIO'
       and (p_desde is null or v.fecha_visita >= p_desde)
       and (p_hasta is null or v.fecha_visita < date_add(p_hasta, interval 1 day))
     order by v.fecha_visita desc, dv.id_detalle desc
     limit 500;
end$$
delimiter ;
