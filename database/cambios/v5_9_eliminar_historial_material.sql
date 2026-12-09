-- ============================================================
-- v5_9_eliminar_historial_material.sql
-- Eliminacion definitiva del historial de un material y
-- notificaciones con desglose de movimientos.
--
-- Flujo en dos pasos:
--   1. sp_eliminar_material: valida la sesion, captura el desglose
--      actual y crea DOS notificaciones (ENCARGADO/DESARROLLADOR).
--      NO borra el material ni su historial.
--   2. sp_eliminar_historial_material: confirma la eliminacion
--      definitiva. Borra las lineas hijas y el material, y marca
--      las notificaciones como historial_borrado = true.
--
-- Los triggers de inmutabilidad siguen bloqueando DELETE por
-- defecto. Solo se permite dentro del procedimiento autorizado,
-- mediante la variable de sesion @v5_9_borrado_historial_autorizado.
--
-- Se ejecuta sobre la base activa seleccionada. Despues reaplicar
-- 07_permisos_plantilla.sql para conceder el procedimiento nuevo a
-- rol_inventario_administracion.
-- ============================================================

-- ---------- Columnas nuevas en notificaciones_sistema ----------
drop procedure if exists sp_v5_9_add_column;
delimiter $$
create procedure sp_v5_9_add_column(
    in p_tabla varchar(64),
    in p_columna varchar(64),
    in p_definicion varchar(255)
)
begin
    if not exists (
        select 1
          from information_schema.columns
         where table_schema = database()
           and table_name = p_tabla
           and column_name = p_columna
    ) then
        set @sql_v5_9 = concat(
            'alter table `', replace(p_tabla, '`', '``'),
            '` add column `', replace(p_columna, '`', '``'), '` ', p_definicion
        );
        prepare stmt_v5_9 from @sql_v5_9;
        execute stmt_v5_9;
        deallocate prepare stmt_v5_9;
    end if;
end$$
delimiter ;

call sp_v5_9_add_column('notificaciones_sistema', 'desglose_movimientos', 'text null after detalle');
call sp_v5_9_add_column('notificaciones_sistema', 'historial_borrado', 'boolean not null default false after desglose_movimientos');
call sp_v5_9_add_column('notificaciones_sistema', 'fecha_historial_borrado', 'datetime null after historial_borrado');

drop procedure if exists sp_v5_9_add_column;

-- ---------- Desglose reutilizable de movimientos ----------
drop function if exists fn_desglose_movimientos_material;
delimiter $$
create function fn_desglose_movimientos_material(p_id_material varchar(30))
returns text
reads sql data
begin
    declare v_nombre varchar(100);
    declare v_stock int unsigned;
    declare v_activo boolean;
    declare v_es_carnet boolean;

    declare v_kardex int unsigned default 0;
    declare v_kardex_entradas int default 0;
    declare v_kardex_salidas int default 0;
    declare v_kardex_ultima datetime;
    declare v_kardex_ultimo_tipo varchar(25);

    declare v_visitas_lineas int unsigned default 0;
    declare v_visitas_encabezados int unsigned default 0;
    declare v_visitas_cantidad int unsigned default 0;
    declare v_visitas_entregas int unsigned default 0;
    declare v_visitas_extravios int unsigned default 0;
    declare v_visitas_devoluciones int unsigned default 0;

    declare v_compras_lineas int unsigned default 0;
    declare v_compras_solicitudes int unsigned default 0;
    declare v_compras_cantidad int unsigned default 0;

    declare v_ingresos_lineas int unsigned default 0;
    declare v_ingresos_encabezados int unsigned default 0;
    declare v_ingresos_cantidad int unsigned default 0;
    declare v_ingresos_buenos int unsigned default 0;
    declare v_ingresos_malos int unsigned default 0;
    declare v_ingresos_no_solicitados int unsigned default 0;

    declare v_mermas int unsigned default 0;
    declare v_mermas_cantidad int unsigned default 0;
    declare v_mermas_motivo varchar(255);

    declare v_devoluciones int unsigned default 0;
    declare v_devoluciones_cantidad int unsigned default 0;

    declare v_carnets int unsigned default 0;
    declare v_total int unsigned default 0;

    select nombre_material, cantidad_material, activo, es_carnet
      into v_nombre, v_stock, v_activo, v_es_carnet
      from materiales
     where id_material = p_id_material;

    if v_nombre is null then
        return null;
    end if;

    select count(*),
           coalesce(sum(case when cantidad_movimiento > 0 then cantidad_movimiento else 0 end), 0),
           coalesce(sum(case when cantidad_movimiento < 0 then -cantidad_movimiento else 0 end), 0),
           max(fecha_movimiento)
      into v_kardex, v_kardex_entradas, v_kardex_salidas, v_kardex_ultima
      from kardex
     where id_material = p_id_material;

    if v_kardex > 0 then
        select tipo_movimiento
          into v_kardex_ultimo_tipo
          from kardex
         where id_material = p_id_material
         order by fecha_movimiento desc, id_movimiento desc
         limit 1;
    end if;

    select count(*), count(distinct id_visita), coalesce(sum(cantidad), 0),
           coalesce(sum(tipo_movimiento = 'ENTREGA'), 0),
           coalesce(sum(tipo_movimiento = 'EXTRAVIO'), 0),
           coalesce(sum(tipo_movimiento = 'DEVOLUCION_EMPLEADO'), 0)
      into v_visitas_lineas, v_visitas_encabezados, v_visitas_cantidad,
           v_visitas_entregas, v_visitas_extravios, v_visitas_devoluciones
      from detalle_visita
     where id_material = p_id_material;

    select count(*), count(distinct id_solicitud_compra), coalesce(sum(cantidad_solicitada), 0)
      into v_compras_lineas, v_compras_solicitudes, v_compras_cantidad
      from detalle_solicitud_compra
     where id_material = p_id_material;

    select count(*), count(distinct id_ingreso), coalesce(sum(cantidad), 0),
           coalesce(sum(estado_material = 'BUEN_ESTADO'), 0),
           coalesce(sum(estado_material = 'MAL_ESTADO'), 0),
           coalesce(sum(estado_material = 'NO_ES_LO_SOLICITADO'), 0)
      into v_ingresos_lineas, v_ingresos_encabezados, v_ingresos_cantidad,
           v_ingresos_buenos, v_ingresos_malos, v_ingresos_no_solicitados
      from detalle_ingreso
     where id_material = p_id_material;

    select count(*), coalesce(sum(cantidad), 0)
      into v_mermas, v_mermas_cantidad
      from mermas
     where id_material = p_id_material;

    if v_mermas > 0 then
        select motivo
          into v_mermas_motivo
          from mermas
         where id_material = p_id_material
         order by fecha_merma desc, id_merma desc
         limit 1;
    end if;

    select count(*), coalesce(sum(dp.cantidad), 0)
      into v_devoluciones, v_devoluciones_cantidad
      from devoluciones_proveedor dp
      join detalle_ingreso di on di.id_detalle_ingreso = dp.id_detalle_ingreso
     where di.id_material = p_id_material;

    select count(*)
      into v_carnets
      from carnet_emitido ce
      join detalle_visita dv on dv.id_detalle = ce.id_detalle_entrega
     where dv.id_material = p_id_material;

    set v_total = v_kardex + v_visitas_lineas + v_compras_lineas
                + v_ingresos_lineas + v_mermas + v_devoluciones + v_carnets;

    return concat_ws(char(10),
        concat('Material: ', v_nombre, ' (', p_id_material, ')'),
        concat('Stock actual: ', v_stock, ' unidades | Estado: ',
               if(v_activo, 'Activo', 'Inactivo'),
               ' | Tipo: ', if(v_es_carnet, 'Carné', 'Consumible')),
        concat('Kardex: ', v_kardex, ' movimiento(s) | Entradas: +', v_kardex_entradas,
               ' | Salidas: -', v_kardex_salidas,
               if(v_kardex > 0,
                  concat(' | Último: ', date_format(v_kardex_ultima, '%d/%m/%Y %H:%i'),
                         ' (', v_kardex_ultimo_tipo, ')'),
                  '')),
        concat('Visitas: ', v_visitas_lineas, ' línea(s) en ', v_visitas_encabezados,
               ' visita(s) | Entregas: ', v_visitas_entregas,
               ' | Extravíos: ', v_visitas_extravios,
               ' | Devoluciones: ', v_visitas_devoluciones,
               ' | Cantidad: ', v_visitas_cantidad),
        concat('Solicitudes de compra: ', v_compras_lineas, ' línea(s) en ',
               v_compras_solicitudes, ' solicitud(es) | Cantidad solicitada: ',
               v_compras_cantidad),
        concat('Ingresos: ', v_ingresos_lineas, ' línea(s) en ', v_ingresos_encabezados,
               ' ingreso(s) | BUEN_ESTADO: ', v_ingresos_buenos,
               ' | MAL_ESTADO: ', v_ingresos_malos,
               ' | NO_ES_LO_SOLICITADO: ', v_ingresos_no_solicitados,
               ' | Cantidad: ', v_ingresos_cantidad),
        concat('Mermas: ', v_mermas, ' | Cantidad: ', v_mermas_cantidad,
               if(v_mermas > 0, concat(' | Último motivo: ', v_mermas_motivo), '')),
        concat('Devoluciones a proveedor: ', v_devoluciones,
               ' | Cantidad: ', v_devoluciones_cantidad),
        concat('Carnets emitidos: ', v_carnets),
        concat('Total de registros de historial: ', v_total)
    );
end$$
delimiter ;

-- ---------- Triggers de inmutabilidad con excepcion controlada ----------
-- El procedimiento autorizado activa @v5_9_borrado_historial_autorizado = 1
-- solo durante la eliminacion definitiva. Fuera de ese procedimiento los
-- DELETE siguen rechazandose exactamente como antes.

drop trigger if exists trg_detalle_visita_bd;
delimiter $$
create trigger trg_detalle_visita_bd before delete on detalle_visita for each row
begin
    if coalesce(@v5_9_borrado_historial_autorizado, 0) <> 1 then
        signal sqlstate '45000' set message_text = 'detalle_visita es inmutable: no se puede eliminar una linea registrada';
    end if;
end$$
delimiter ;

drop trigger if exists trg_kardex_bd;
delimiter $$
create trigger trg_kardex_bd before delete on kardex for each row
begin
    if coalesce(@v5_9_borrado_historial_autorizado, 0) <> 1 then
        signal sqlstate '45000' set message_text = 'kardex es inmutable: un error se corrige con un movimiento AJUSTE, no borrando';
    end if;
end$$
delimiter ;

drop trigger if exists trg_detalle_ingreso_bd;
delimiter $$
create trigger trg_detalle_ingreso_bd before delete on detalle_ingreso for each row
begin
    if coalesce(@v5_9_borrado_historial_autorizado, 0) <> 1 then
        signal sqlstate '45000' set message_text = 'detalle_ingreso es inmutable: no se puede eliminar una linea registrada';
    end if;
end$$
delimiter ;

drop trigger if exists trg_devoluciones_proveedor_bd;
delimiter $$
create trigger trg_devoluciones_proveedor_bd before delete on devoluciones_proveedor for each row
begin
    if coalesce(@v5_9_borrado_historial_autorizado, 0) <> 1 then
        signal sqlstate '45000' set message_text = 'devoluciones_proveedor es inmutable: no se puede eliminar una devolucion registrada';
    end if;
end$$
delimiter ;

drop trigger if exists trg_mermas_bd;
delimiter $$
create trigger trg_mermas_bd before delete on mermas for each row
begin
    if coalesce(@v5_9_borrado_historial_autorizado, 0) <> 1 then
        signal sqlstate '45000' set message_text = 'mermas es inmutable: una correccion se registra como AJUSTE autorizado';
    end if;
end$$
delimiter ;

drop trigger if exists trg_carnet_emitido_bd;
delimiter $$
create trigger trg_carnet_emitido_bd before delete on carnet_emitido for each row
begin
    if coalesce(@v5_9_borrado_historial_autorizado, 0) <> 1 then
        signal sqlstate '45000' set message_text = 'carnet_emitido es inmutable: una correccion se registra como nueva operacion';
    end if;
end$$
delimiter ;

-- ---------- Procedimientos ----------
drop procedure if exists sp_eliminar_material;
drop procedure if exists sp_listar_notificaciones;
drop procedure if exists sp_eliminar_historial_material;

delimiter $$

-- 1. Solicitud de eliminacion: crea las notificaciones con el desglose.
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
    declare v_pendientes int unsigned;
    declare v_fecha datetime;
    declare v_detalle varchar(500);
    declare v_desglose text;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    if p_id_usuario is null or p_id_persona is null
       or p_id_material is null or char_length(trim(p_id_material)) = 0 then
        signal sqlstate '45000' set message_text = 'Datos inválidos para solicitar la eliminación del material';
    end if;

    start transaction;

    select max(activo), max(rol), max(id_persona), max(usuario)
      into v_activo_usuario, v_rol_usuario, v_persona_usuario, v_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario no existe o está inactivo';
    end if;

    if v_rol_usuario not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Solo ENCARGADO o DESARROLLADOR puede solicitar la eliminación de materiales';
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

    select nombre_material
      into v_nombre_material
      from materiales
     where id_material = trim(p_id_material)
       for update;

    if v_nombre_material is null then
        signal sqlstate '45000' set message_text = 'El material especificado no existe';
    end if;

    select count(*)
      into v_pendientes
      from notificaciones_sistema
     where tipo = 'ELIMINACION_MATERIAL'
       and id_material_eliminado = trim(p_id_material)
       and historial_borrado = false
       and eliminado = false;

    if v_pendientes > 0 then
        signal sqlstate '45000' set message_text = 'Ya existe una solicitud pendiente para este material. Confirme o elimine la notificacion en Notificaciones.';
    end if;

    set v_fecha = current_timestamp;
    set v_desglose = fn_desglose_movimientos_material(trim(p_id_material));
    set v_detalle = left(concat(
        'El usuario ', v_usuario,
        ' (', v_nombre_persona, ', rol ', v_rol_usuario, ')',
        ' solicitó la eliminación del material "', v_nombre_material,
        '" (código ', trim(p_id_material), ').',
        ' El material y su historial se conservan hasta que se confirme la eliminación definitiva.',
        ' Fecha y hora: ', date_format(v_fecha, '%d/%m/%Y %H:%i:%s'), '.'
    ), 500);

    insert into notificaciones_sistema
        (tipo, id_usuario_elimino, usuario_elimino, rol_usuario_elimino,
         id_persona_elimino, nombre_persona_elimino,
         id_material_eliminado, nombre_material_eliminado,
         detalle, desglose_movimientos, destinatario_rol, fecha_evento,
         historial_borrado)
    values
        ('ELIMINACION_MATERIAL', p_id_usuario, v_usuario, v_rol_usuario,
         p_id_persona, v_nombre_persona,
         trim(p_id_material), v_nombre_material,
         v_detalle, v_desglose, 'ENCARGADO', v_fecha, false),
        ('ELIMINACION_MATERIAL', p_id_usuario, v_usuario, v_rol_usuario,
         p_id_persona, v_nombre_persona,
         trim(p_id_material), v_nombre_material,
         v_detalle, v_desglose, 'DESARROLLADOR', v_fecha, false);

    commit;
end$$

-- 2. Listado de notificaciones del rol, con desglose actualizado.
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
           detalle,
           case
               when historial_borrado = false then
                   coalesce(fn_desglose_movimientos_material(id_material_eliminado),
                            desglose_movimientos)
               else desglose_movimientos
           end as desglose_movimientos,
           historial_borrado, fecha_historial_borrado,
           fecha_evento, leido, fecha_lectura
      from notificaciones_sistema
     where destinatario_rol = v_rol_usuario
       and eliminado = false
     order by fecha_evento desc, id_notificacion desc;
end$$

-- 3. Confirmacion de la eliminacion definitiva del historial y del material.
create procedure sp_eliminar_historial_material(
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
    declare v_notificaciones int unsigned;
    declare v_pendiente_rol int unsigned;
    declare v_desglose text;

    declare exit handler for sqlexception
    begin
        set @v5_9_borrado_historial_autorizado = 0;
        rollback;
        resignal;
    end;

    if p_id_usuario is null or p_id_persona is null
       or p_id_material is null or char_length(trim(p_id_material)) = 0 then
        signal sqlstate '45000' set message_text = 'Datos inválidos para eliminar el historial del material';
    end if;

    set @v5_9_borrado_historial_autorizado = 0;

    start transaction;

    select max(activo), max(rol), max(id_persona), max(usuario)
      into v_activo_usuario, v_rol_usuario, v_persona_usuario, v_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario no existe o está inactivo';
    end if;

    if v_rol_usuario not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Solo ENCARGADO o DESARROLLADOR puede eliminar el historial de materiales';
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

    select nombre_material
      into v_nombre_material
      from materiales
     where id_material = trim(p_id_material)
       for update;

    if v_nombre_material is null then
        -- Idempotencia: si el material ya fue borrado, solo se confirman
        -- las notificaciones que sigan pendientes de marcar.
        select count(*)
          into v_notificaciones
          from notificaciones_sistema
         where tipo = 'ELIMINACION_MATERIAL'
           and id_material_eliminado = trim(p_id_material);

        if v_notificaciones > 0 then
            update notificaciones_sistema
               set historial_borrado = true,
                   fecha_historial_borrado = coalesce(fecha_historial_borrado, current_timestamp)
             where tipo = 'ELIMINACION_MATERIAL'
               and id_material_eliminado = trim(p_id_material)
               and historial_borrado = false;
            commit;
            leave main;
        end if;

        signal sqlstate '45000' set message_text = 'El material especificado no existe';
    end if;

    select count(*)
      into v_pendiente_rol
      from notificaciones_sistema
     where tipo = 'ELIMINACION_MATERIAL'
       and id_material_eliminado = trim(p_id_material)
       and destinatario_rol = v_rol_usuario
       and eliminado = false
       and historial_borrado = false;

    if v_pendiente_rol = 0 then
        signal sqlstate '45000' set message_text = 'No existe una solicitud de eliminación pendiente para su rol';
    end if;

    set v_desglose = fn_desglose_movimientos_material(trim(p_id_material));
    set @v5_9_borrado_historial_autorizado = 1;

    -- Orden obligatorio por las llaves foraneas:
    -- carnets -> kardex -> devoluciones -> ingresos -> compras ->
    -- visitas (devoluciones primero) -> mermas -> material.
    delete from carnet_emitido
     where id_detalle_entrega in (
         select id_detalle
           from detalle_visita
          where id_material = trim(p_id_material)
     );

    delete from kardex
     where id_material = trim(p_id_material);

    delete from devoluciones_proveedor
     where id_detalle_ingreso in (
         select id_detalle_ingreso
           from detalle_ingreso
          where id_material = trim(p_id_material)
     );

    delete from detalle_ingreso
     where id_material = trim(p_id_material);

    delete from detalle_solicitud_compra
     where id_material = trim(p_id_material);

    delete from detalle_visita
     where id_material = trim(p_id_material)
       and id_detalle_origen is not null;

    delete from detalle_visita
     where id_material = trim(p_id_material);

    delete from mermas
     where id_material = trim(p_id_material);

    delete from materiales
     where id_material = trim(p_id_material);

    update notificaciones_sistema
       set historial_borrado = true,
           fecha_historial_borrado = current_timestamp,
           desglose_movimientos = coalesce(v_desglose, desglose_movimientos)
     where tipo = 'ELIMINACION_MATERIAL'
       and id_material_eliminado = trim(p_id_material)
       and historial_borrado = false;

    set @v5_9_borrado_historial_autorizado = 0;

    commit;
end$$

delimiter ;
