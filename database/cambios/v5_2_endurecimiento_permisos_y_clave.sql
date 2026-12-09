-- ============================================================
-- v5_2_endurecimiento_permisos_y_clave.sql
-- Migracion incremental e idempotente para bases existentes (T2.3 y T2.4):
--   1. Corrige permisos por rol: revoca de rol_inventario_operacion los
--      procedimientos administrativos (ajustes, estado material, cierre reporte,
--      cambio de clave), los asigna a rol_inventario_administracion y devuelve
--      sp_reabrir_reporte_observado a rol_inventario_operacion.
--   2. Actualiza sp_cambiar_clave para exigir id_usuario_admin e id_persona_admin.
-- Ejecutar como administrador (root) sobre inventario_recursos_humanos_in4av.
-- ============================================================

use inventario_recursos_humanos_in4av;

create role if not exists 'rol_inventario_operacion';
create role if not exists 'rol_inventario_administracion';
grant 'rol_inventario_operacion' to 'rol_inventario_administracion';

-- 1. Revocar permisos administrativos heredados indebidamente en operacion
drop procedure if exists sp_revocar_si_existe_en_rol;
delimiter $$
create procedure sp_revocar_si_existe_en_rol(
    in p_rol varchar(64),
    in p_rutina varchar(64)
)
begin
    -- 1403: el rol no tenia ese permiso. Se ignora para que sea idempotente.
    -- (information_schema.role_routine_grants solo muestra roles habilitados para
    -- la sesion y su columna grantee no lleva host: no sirve como comprobacion.)
    declare continue handler for 1403 begin end;

    set @sql_revocar := concat(
        'revoke execute on procedure `', replace(database(), '`', '``'), '`.`',
        replace(p_rutina, '`', '``'), '` from ''', replace(p_rol, '''', ''''''), ''''
    );
    prepare stmt_revocar from @sql_revocar;
    execute stmt_revocar;
    deallocate prepare stmt_revocar;
end$$
delimiter ;

call sp_revocar_si_existe_en_rol('rol_inventario_operacion', 'sp_ajustar_stock_material');
call sp_revocar_si_existe_en_rol('rol_inventario_operacion', 'sp_cambiar_estado_material');
call sp_revocar_si_existe_en_rol('rol_inventario_operacion', 'sp_cambiar_estado_reporte');
call sp_revocar_si_existe_en_rol('rol_inventario_operacion', 'sp_cambiar_clave');
drop procedure sp_revocar_si_existe_en_rol;

-- 2. Actualizar sp_cambiar_clave para validar administrador activo (T2.3)
drop procedure if exists sp_cambiar_clave;
delimiter $$
create procedure sp_cambiar_clave(
    in p_id_usuario_admin   int unsigned,
    in p_id_persona_admin   int unsigned,
    in p_id_usuario_destino int unsigned,
    in p_password_hash      varchar(255)
)
main: begin
    declare v_activo_admin boolean;
    declare v_rol_admin varchar(15);
    declare v_persona_admin int unsigned;
    declare v_activo_destino boolean;

    if p_id_usuario_admin is null or p_id_persona_admin is null or p_id_usuario_destino is null
       or p_password_hash is null
       or trim(p_password_hash) not regexp '^[$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}$'
       or cast(substring(trim(p_password_hash), 5, 2) as unsigned) < 12 then
        signal sqlstate '45000' set message_text = 'El cambio de clave requiere administrador valido y hash BCrypt de costo 12 o mayor';
    end if;

    select max(activo), max(rol), max(id_persona)
      into v_activo_admin, v_rol_admin, v_persona_admin
      from usuarios
     where id_usuario = p_id_usuario_admin;
    if v_activo_admin is null or v_activo_admin <> true
       or v_rol_admin not in ('ENCARGADO', 'DESARROLLADOR')
       or v_persona_admin is null or v_persona_admin <> p_id_persona_admin then
        signal sqlstate '45000' set message_text = 'Solo un administrador activo puede cambiar claves';
    end if;
    if exists (select 1 from personal_atencion where id_persona = p_id_persona_admin and activo = false) then
        signal sqlstate '45000' set message_text = 'La persona administradora esta inactiva';
    end if;

    select max(activo)
      into v_activo_destino
      from usuarios
     where id_usuario = p_id_usuario_destino
       and usuario <> 'carga_inicial';
    if v_activo_destino is null or v_activo_destino <> true then
        signal sqlstate '45000' set message_text = 'El usuario activo no existe o no puede cambiar clave';
    end if;

    update usuarios
       set password_hash = trim(p_password_hash)
     where id_usuario = p_id_usuario_destino
       and activo = true
       and usuario <> 'carga_inicial';
end$$
delimiter ;

-- 3. Reafirmar permisos correctos por rol
grant execute on procedure inventario_recursos_humanos_in4av.sp_ajustar_stock_material
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_cambiar_estado_material
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_cambiar_estado_reporte
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_cambiar_clave
    to 'rol_inventario_administracion';

grant execute on procedure inventario_recursos_humanos_in4av.sp_reabrir_reporte_observado
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_reabrir_reporte_observado
    to 'rol_inventario_administracion';
