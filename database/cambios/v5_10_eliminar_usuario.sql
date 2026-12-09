-- ============================================================
-- v5_10_eliminar_usuario.sql
-- Eliminacion definitiva (logica) de cuentas de usuario desde
-- la pantalla de Administracion.
--
-- Flujo:
--   1. sp_eliminar_usuario marca la cuenta destino como eliminada
--      (activo = false, eliminado = true). No borra filas: los
--      historiales (visitas, kardex, solicitudes, ingresos, mermas,
--      reportes, verificaciones) conservan su trazabilidad.
--   2. La desactivacion tradicional sigue disponible con
--      sp_cambiar_estado_usuario (activar / desactivar).
--
-- Validaciones:
--   - Solo un administrador activo (ENCARGADO/DESARROLLADOR) puede.
--   - No se puede eliminar la propia cuenta.
--   - No se elimina la cuenta de arranque 'carga_inicial'.
--   - Si el destino es administrador debe quedar otro activo.
--
-- Se ejecuta sobre la base activa seleccionada. Despues reaplicar
-- 07_permisos_plantilla.sql para conceder el procedimiento nuevo a
-- rol_inventario_administracion.
-- ============================================================

-- ---------- Columna nueva en usuarios ----------
drop procedure if exists sp_v5_10_add_column;
delimiter $$
create procedure sp_v5_10_add_column(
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
        set @sql_v5_10 = concat(
            'alter table `', replace(p_tabla, '`', '``'),
            '` add column `', replace(p_columna, '`', '``'), '` ', p_definicion
        );
        prepare stmt_v5_10 FROM @sql_v5_10;
        execute stmt_v5_10;
        deallocate prepare stmt_v5_10;
    end if;
end$$
delimiter ;

call sp_v5_10_add_column('usuarios', 'eliminado', 'boolean not null default false after activo');
drop procedure if exists sp_v5_10_add_column;

-- ---------- Borrado definitivo de usuario ----------
drop procedure if exists sp_eliminar_usuario;
delimiter $$
create procedure sp_eliminar_usuario(
    in p_id_usuario_admin int unsigned,
    in p_id_persona_admin int unsigned,
    in p_id_usuario_destino int unsigned
)
main: begin
    declare v_activo_admin boolean;
    declare v_rol_admin varchar(15);
    declare v_persona_admin int unsigned;
    declare v_usuario_destino varchar(25);
    declare v_rol_destino varchar(15);
    declare v_eliminado_destino boolean;
    declare v_administradores_restantes int unsigned;

    if p_id_usuario_admin is null or p_id_persona_admin is null
       or p_id_usuario_destino is null then
        signal sqlstate '45000' set message_text = 'Faltan datos para eliminar el usuario';
    end if;
    if p_id_usuario_admin = p_id_usuario_destino then
        signal sqlstate '45000' set message_text = 'No se puede eliminar la propia cuenta';
    end if;

    select max(activo), max(rol), max(id_persona)
      into v_activo_admin, v_rol_admin, v_persona_admin
      from usuarios
     where id_usuario = p_id_usuario_admin;
    if v_activo_admin is null or v_activo_admin <> true
       or v_rol_admin not in ('ENCARGADO', 'DESARROLLADOR')
       or v_persona_admin <> p_id_persona_admin then
        signal sqlstate '45000' set message_text = 'Solo un administrador activo puede eliminar usuarios';
    end if;

    select usuario, rol, eliminado
      into v_usuario_destino, v_rol_destino, v_eliminado_destino
      from usuarios
     where id_usuario = p_id_usuario_destino;
    if v_rol_destino is null then
        signal sqlstate '45000' set message_text = 'El usuario destino no existe';
    end if;
    if v_usuario_destino = 'carga_inicial' then
        signal sqlstate '45000' set message_text = 'No se puede eliminar la cuenta de carga inicial';
    end if;
    if v_eliminado_destino = true then
        signal sqlstate '45000' set message_text = 'El usuario destino ya fue eliminado';
    end if;
    if v_rol_destino in ('ENCARGADO', 'DESARROLLADOR') then
        select count(*) into v_administradores_restantes
          from usuarios
         where activo = true and eliminado = false and rol in ('ENCARGADO', 'DESARROLLADOR');
        if v_administradores_restantes <= 0 then
            signal sqlstate '45000' set message_text = 'Debe quedar al menos un administrador activo';
        end if;
    end if;

    update usuarios
       set activo = false, eliminado = true
     where id_usuario = p_id_usuario_destino;
end$$
delimiter ;
