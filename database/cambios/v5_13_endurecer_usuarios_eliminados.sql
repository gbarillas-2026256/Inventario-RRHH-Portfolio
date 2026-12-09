-- ============================================================
-- v5_13_endurecer_usuarios_eliminados.sql
-- Hace efectiva la eliminacion logica de usuarios.
--
-- Motivacion (auditoria 2026-12-07, H-03):
--   - sp_obtener_credenciales no filtraba usuarios.eliminado = false.
--   - sp_listar_usuarios mostraba usuarios eliminados como inactivos.
--   - sp_cambiar_estado_usuario podia reactivar una cuenta eliminada.
--   - sp_actualizar_usuario y sp_cambiar_clave no validaban eliminado.
--
-- Esta migracion recrea esos procedimientos y la funcion de diagnostico.
-- Un usuario eliminado:
--   - no aparece en el listado administrativo;
--   - no puede iniciar sesion;
--   - no puede reactivarse, actualizarse ni cambiar de clave.
--
-- Si se necesita restaurar una cuenta, debe ser un flujo explicito y auditado,
-- no una simple activacion.
--
-- Despues de aplicar esta migracion, reaplicar 07_permisos_plantilla.sql
-- porque los procedimientos recreados pierden sus permisos EXECUTE.
--
-- Se ejecuta sobre la base activa seleccionada.
-- ============================================================

drop procedure if exists sp_obtener_credenciales;
drop procedure if exists sp_cambiar_clave;
drop procedure if exists sp_actualizar_usuario;
drop procedure if exists sp_cambiar_estado_usuario;
drop procedure if exists sp_listar_usuarios;
drop function if exists fn_administrador_activo_id;

delimiter $$

-- Devuelve solo el hash y los datos minimos de un usuario activo y no eliminado.
create procedure sp_obtener_credenciales(in p_usuario varchar(25))
main: begin
    if p_usuario is null or char_length(trim(p_usuario)) = 0 then
        signal sqlstate '45000' set message_text = 'El usuario es obligatorio';
    end if;

    select u.id_usuario, u.usuario, u.password_hash, u.rol, u.id_persona,
           p.nombre_completo as persona_atencion
      from usuarios u
      join personal_atencion p on p.id_persona = u.id_persona
     where u.usuario = trim(p_usuario)
       and u.activo = true
       and u.eliminado = false
       and p.activo = true
       and u.usuario <> 'carga_inicial';
end$$

-- Administracion restablece una clave validando al administrador que ejecuta
-- la accion y que el destino no este eliminado.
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
    declare v_eliminado_destino boolean;

    if p_id_usuario_admin is null or p_id_persona_admin is null or p_id_usuario_destino is null
       or p_password_hash is null
       or trim(p_password_hash) not regexp '^[$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}$'
       or cast(substring(trim(p_password_hash), 5, 2) as unsigned) < 12 then
        signal sqlstate '45000' set message_text = 'El cambio de clave requiere administrador valido y hash BCrypt de costo 12 o mayor';
    end if;

    select max(activo), max(rol), max(id_persona)
      into v_activo_admin, v_rol_admin, v_persona_admin
      from usuarios
     where id_usuario = p_id_usuario_admin
       and eliminado = false;
    if v_activo_admin is null or v_activo_admin <> true
       or v_rol_admin not in ('ENCARGADO', 'DESARROLLADOR')
       or v_persona_admin is null or v_persona_admin <> p_id_persona_admin then
        signal sqlstate '45000' set message_text = 'Solo un administrador activo puede cambiar claves';
    end if;
    if exists (select 1 from personal_atencion where id_persona = p_id_persona_admin and activo = false) then
        signal sqlstate '45000' set message_text = 'La persona administradora esta inactiva';
    end if;

    select max(activo), max(eliminado)
      into v_activo_destino, v_eliminado_destino
      from usuarios
     where id_usuario = p_id_usuario_destino
       and usuario <> 'carga_inicial';
    if v_activo_destino is null or v_activo_destino <> true then
        signal sqlstate '45000' set message_text = 'El usuario activo no existe o no puede cambiar clave';
    end if;
    if v_eliminado_destino = true then
        signal sqlstate '45000' set message_text = 'El usuario destino fue eliminado y no puede cambiar clave';
    end if;

    update usuarios
       set password_hash = trim(p_password_hash)
     where id_usuario = p_id_usuario_destino
       and activo = true
       and eliminado = false
       and usuario <> 'carga_inicial';
    if row_count() <> 1 then
        signal sqlstate '45000' set message_text = 'No se pudo cambiar la clave del usuario';
    end if;
end$$

-- Corrige usuario y rol sin borrar historial. Rechaza destinos eliminados.
create procedure sp_actualizar_usuario(
    in p_id_usuario_admin   int unsigned,
    in p_id_persona_admin   int unsigned,
    in p_id_usuario_destino int unsigned,
    in p_usuario            varchar(25),
    in p_rol                varchar(15)
)
main: begin
    declare v_activo_admin boolean;
    declare v_rol_admin varchar(15);
    declare v_persona_admin int unsigned;
    declare v_activo_destino boolean;
    declare v_rol_destino varchar(15);
    declare v_eliminado_destino boolean;
    declare v_administradores_restantes int unsigned;

    if p_id_usuario_destino is null
       or p_usuario is null or trim(p_usuario) not regexp '^[A-Za-z0-9._-]{3,25}$'
       or p_rol is null or p_rol not in ('OPERADOR', 'ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Faltan datos validos para actualizar el usuario';
    end if;

    select max(activo), max(rol), max(id_persona)
      into v_activo_admin, v_rol_admin, v_persona_admin
      from usuarios
     where id_usuario = p_id_usuario_admin
       and eliminado = false;
    if v_activo_admin is null or v_activo_admin <> true
       or v_rol_admin not in ('ENCARGADO', 'DESARROLLADOR')
       or v_persona_admin <> p_id_persona_admin then
        signal sqlstate '45000' set message_text = 'Solo un administrador activo puede actualizar usuarios';
    end if;

    select activo, rol, eliminado
      into v_activo_destino, v_rol_destino, v_eliminado_destino
      from usuarios
     where id_usuario = p_id_usuario_destino
       and usuario <> 'carga_inicial';
    if v_rol_destino is null then
        signal sqlstate '45000' set message_text = 'El usuario destino no existe';
    end if;
    if v_eliminado_destino = true then
        signal sqlstate '45000' set message_text = 'El usuario destino fue eliminado y no puede actualizarse';
    end if;
    if p_id_usuario_destino = p_id_usuario_admin and p_rol <> v_rol_destino then
        signal sqlstate '45000' set message_text = 'No se puede cambiar el propio rol';
    end if;
    if exists (
        select 1 from usuarios
         where usuario = trim(p_usuario)
           and id_usuario <> p_id_usuario_destino
    ) then
        signal sqlstate '45000' set message_text = 'El nombre de usuario ya existe';
    end if;
    if v_activo_destino = true
       and v_rol_destino in ('ENCARGADO', 'DESARROLLADOR')
       and p_rol = 'OPERADOR' then
        select count(*) into v_administradores_restantes
          from usuarios
         where activo = true
           and eliminado = false
           and rol in ('ENCARGADO', 'DESARROLLADOR')
           and id_usuario <> p_id_usuario_destino;
        if v_administradores_restantes = 0 then
            signal sqlstate '45000' set message_text = 'Debe quedar al menos un administrador activo';
        end if;
    end if;

    update usuarios
       set usuario = trim(p_usuario),
           rol = p_rol
     where id_usuario = p_id_usuario_destino
       and eliminado = false;
end$$

-- Activa o desactiva una cuenta. Rechaza destinos eliminados.
create procedure sp_cambiar_estado_usuario(
    in p_id_usuario_admin int unsigned,
    in p_id_persona_admin int unsigned,
    in p_id_usuario_destino int unsigned,
    in p_activo boolean
)
main: begin
    declare v_activo_admin boolean;
    declare v_rol_admin varchar(15);
    declare v_persona_admin int unsigned;
    declare v_rol_destino varchar(15);
    declare v_eliminado_destino boolean;
    declare v_usuarios_admin int unsigned;

    if p_id_usuario_admin is null or p_id_persona_admin is null
       or p_id_usuario_destino is null or p_activo is null then
        signal sqlstate '45000' set message_text = 'Faltan datos para cambiar el estado del usuario';
    end if;
    if p_id_usuario_admin = p_id_usuario_destino then
        signal sqlstate '45000' set message_text = 'No se puede desactivar la propia cuenta';
    end if;

    select max(activo), max(rol), max(id_persona)
      into v_activo_admin, v_rol_admin, v_persona_admin
      from usuarios
     where id_usuario = p_id_usuario_admin
       and eliminado = false;
    if v_activo_admin is null or v_activo_admin <> true
       or v_rol_admin not in ('ENCARGADO', 'DESARROLLADOR')
       or v_persona_admin <> p_id_persona_admin then
        signal sqlstate '45000' set message_text = 'Solo un administrador activo puede cambiar estados';
    end if;

    select rol, eliminado
      into v_rol_destino, v_eliminado_destino
      from usuarios
     where id_usuario = p_id_usuario_destino;
    if v_rol_destino is null then
        signal sqlstate '45000' set message_text = 'El usuario destino no existe';
    end if;
    if v_eliminado_destino = true then
        signal sqlstate '45000' set message_text = 'El usuario destino fue eliminado y no puede reactivarse';
    end if;
    if p_activo = false and v_rol_destino in ('ENCARGADO', 'DESARROLLADOR') then
        select count(*) into v_usuarios_admin
          from usuarios
         where activo = true
           and eliminado = false
           and rol in ('ENCARGADO', 'DESARROLLADOR');
        if v_usuarios_admin <= 1 then
            signal sqlstate '45000' set message_text = 'Debe quedar al menos un administrador activo';
        end if;
    end if;

    update usuarios
       set activo = p_activo
     where id_usuario = p_id_usuario_destino
       and eliminado = false
       and usuario <> 'carga_inicial';
    if row_count() <> 1 then
        signal sqlstate '45000' set message_text = 'No se puede cambiar el estado de ese usuario';
    end if;
end$$

-- Lista administrativa: excluye eliminados y nunca expone password_hash.
create procedure sp_listar_usuarios(
    in p_id_usuario_admin int unsigned,
    in p_id_persona_admin int unsigned
)
main: begin
    declare v_activo_admin boolean;
    declare v_rol_admin varchar(15);
    declare v_persona_admin int unsigned;

    select max(activo), max(rol), max(id_persona)
      into v_activo_admin, v_rol_admin, v_persona_admin
      from usuarios
     where id_usuario = p_id_usuario_admin
       and eliminado = false;
    if v_activo_admin is null or v_activo_admin <> true
       or v_rol_admin not in ('ENCARGADO', 'DESARROLLADOR')
       or v_persona_admin <> p_id_persona_admin then
        signal sqlstate '45000' set message_text = 'Solo un administrador activo puede listar usuarios';
    end if;

    select u.id_usuario, u.usuario, u.nombre_completo, u.rol, u.activo,
           u.id_persona, p.nombre_completo as persona_atencion
      from usuarios u
      join personal_atencion p on p.id_persona = u.id_persona
     where u.usuario <> 'carga_inicial'
       and u.eliminado = false
     order by u.activo desc, u.usuario;
end$$

-- Diagnostico: devuelve el id del primer administrador activo y no eliminado.
create function fn_administrador_activo_id()
returns int unsigned
reads sql data
begin
    declare v_id int unsigned default 0;
    select min(id_usuario) into v_id
      from usuarios
     where activo = true
       and eliminado = false
       and rol in ('ENCARGADO', 'DESARROLLADOR')
       and usuario <> 'carga_inicial';
    return coalesce(v_id, 0);
end$$

delimiter ;
