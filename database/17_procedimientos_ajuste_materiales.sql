-- ============================================================
-- 17_procedimientos_ajuste_materiales.sql
-- Procedimientos para el reabastecimiento / ajuste de stock y baja lógica de materiales y carnets
-- Se ejecuta sobre la base activa; en produccion reaplicar 07_permisos_plantilla.sql.
-- ============================================================

drop procedure if exists sp_ajustar_stock_material;
drop procedure if exists sp_cambiar_estado_material;

delimiter $$

-- 1. Reabastecer o ajustar stock de un material o carnet existente
create procedure sp_ajustar_stock_material(
    in p_id_usuario      int unsigned,
    in p_id_persona      int unsigned,
    in p_id_material     varchar(30),
    in p_cantidad_ajuste int,
    in p_motivo          varchar(255)
)
main: begin
    declare v_activo_usuario boolean;
    declare v_rol_usuario varchar(15);
    declare v_persona_usuario int unsigned;
    declare v_activo_persona boolean;
    declare v_stock int unsigned;
    declare v_activo_material boolean;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    if p_id_usuario is null or p_id_persona is null
       or p_id_material is null or char_length(trim(p_id_material)) = 0
       or p_cantidad_ajuste is null or p_cantidad_ajuste = 0
       or p_motivo is null or char_length(trim(p_motivo)) = 0 then
        signal sqlstate '45000' set message_text = 'El ajuste de stock requiere material, cantidad no cero y motivo justificado';
    end if;

    start transaction;

    -- Validar usuario y rol administrativo
    select max(activo), max(rol), max(id_persona)
      into v_activo_usuario, v_rol_usuario, v_persona_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario no existe o está inactivo';
    end if;

    if v_rol_usuario not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Solo un usuario con rol ENCARGADO o DESARROLLADOR puede ajustar el stock';
    end if;

    -- Validar persona responsable
    select max(activo) into v_activo_persona
      from personal_atencion
     where id_persona = p_id_persona;

    if v_activo_persona is null or v_activo_persona <> true then
        signal sqlstate '45000' set message_text = 'La persona responsable no existe o está inactiva';
    end if;

    if v_persona_usuario is not null and v_persona_usuario <> p_id_persona then
        signal sqlstate '45000' set message_text = 'El usuario está ligado a otra persona de atención';
    end if;

    -- Consultar material y stock actual
    select cantidad_material, activo
      into v_stock, v_activo_material
      from materiales
     where id_material = trim(p_id_material)
       for update;

    if v_stock is null then
        signal sqlstate '45000' set message_text = 'El material especificado no existe en el catálogo';
    end if;

    if v_activo_material <> true then
        signal sqlstate '45000' set message_text = 'No se puede ajustar el stock de un material inactivo/desactivado';
    end if;

    if cast(v_stock as signed) + p_cantidad_ajuste < 0 then
        signal sqlstate '45000' set message_text = 'El ajuste no puede dejar el stock de bodega en valor negativo';
    end if;

    -- Registrar movimiento en kardex
    insert into kardex
        (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior,
         motivo, id_usuario, id_persona)
    values
        (trim(p_id_material), 'AJUSTE', p_cantidad_ajuste, v_stock, v_stock + p_cantidad_ajuste,
         trim(p_motivo), p_id_usuario, p_id_persona);

    -- Actualizar stock en materiales
    update materiales
       set cantidad_material = v_stock + p_cantidad_ajuste
     where id_material = trim(p_id_material);

    commit;
end$$

-- 2. Desactivar / Eliminar (Baja lógica) o reactivar un material en el catálogo
create procedure sp_cambiar_estado_material(
    in p_id_usuario   int unsigned,
    in p_id_material  varchar(30),
    in p_nuevo_estado boolean
)
main: begin
    declare v_activo_usuario boolean;
    declare v_rol_usuario varchar(15);
    declare v_existe boolean;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    if p_id_usuario is null
       or p_id_material is null or char_length(trim(p_id_material)) = 0
       or p_nuevo_estado is null then
        signal sqlstate '45000' set message_text = 'Datos inválidos para cambiar estado del material';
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
        signal sqlstate '45000' set message_text = 'Solo ENCARGADO o DESARROLLADOR puede activar o desactivar materiales';
    end if;

    select count(*) > 0 into v_existe
      from materiales
     where id_material = trim(p_id_material)
       for update;

    if v_existe <> true then
        signal sqlstate '45000' set message_text = 'El material especificado no existe';
    end if;

    update materiales
       set activo = p_nuevo_estado
     where id_material = trim(p_id_material);

    commit;
end$$

delimiter ;

-- Permisos definidos centralmente en 07_permisos_plantilla.sql (exclusivos de rol_inventario_administracion).
