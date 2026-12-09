-- ============================================================
-- 14_procedimientos_catalogo_personal.sql (v5)
-- Catalogo de responsables de turno e impresion, ligado a cuentas
-- empresariales individuales administradas por ENCARGADO/DESARROLLADOR.
-- Se ejecuta sobre la base activa; en produccion reaplicar 07_permisos_plantilla.sql.
-- ============================================================

drop procedure if exists sp_listar_personal_turno;
drop procedure if exists sp_crear_personal_atencion;
drop procedure if exists sp_actualizar_personal_atencion;
drop procedure if exists sp_cambiar_estado_personal_atencion;

delimiter $$

create procedure sp_listar_personal_turno()
begin
    select id_persona, nombre_completo
      from personal_atencion
     where activo = true
     order by nombre_completo;
end$$

create procedure sp_crear_personal_atencion(
    in p_id_usuario_admin int unsigned,
    in p_id_persona_admin int unsigned,
    in p_nombre_completo varchar(100),
    out p_id_persona_nueva int unsigned
)
main: begin
    declare v_activo_admin boolean;
    declare v_rol_admin varchar(15);
    declare v_persona_admin int unsigned;

    set p_id_persona_nueva = null;
    if p_nombre_completo is null or char_length(trim(p_nombre_completo)) = 0
       or char_length(trim(p_nombre_completo)) > 100 then
        signal sqlstate '45000' set message_text = 'El nombre del personal es obligatorio';
    end if;

    select max(activo), max(rol), max(id_persona)
      into v_activo_admin, v_rol_admin, v_persona_admin
      from usuarios
     where id_usuario = p_id_usuario_admin;
    if v_activo_admin is null or v_activo_admin <> true
       or v_rol_admin not in ('ENCARGADO', 'DESARROLLADOR')
       or v_persona_admin is null or v_persona_admin <> p_id_persona_admin then
        signal sqlstate '45000' set message_text = 'Solo un administrador activo puede administrar el personal';
    end if;
    if exists (select 1 from personal_atencion where nombre_completo = trim(p_nombre_completo)) then
        signal sqlstate '45000' set message_text = 'Ya existe una persona con ese nombre';
    end if;

    insert into personal_atencion (nombre_completo)
    values (trim(p_nombre_completo));
    set p_id_persona_nueva = last_insert_id();
end$$

create procedure sp_actualizar_personal_atencion(
    in p_id_usuario_admin int unsigned,
    in p_id_persona_admin int unsigned,
    in p_id_persona_destino int unsigned,
    in p_nombre_completo varchar(100)
)
main: begin
    declare v_activo_admin boolean;
    declare v_rol_admin varchar(15);
    declare v_persona_admin int unsigned;

    if p_id_persona_destino is null or p_nombre_completo is null
       or char_length(trim(p_nombre_completo)) = 0 or char_length(trim(p_nombre_completo)) > 100 then
        signal sqlstate '45000' set message_text = 'Faltan datos para actualizar el personal';
    end if;
    select max(activo), max(rol), max(id_persona)
      into v_activo_admin, v_rol_admin, v_persona_admin
      from usuarios
     where id_usuario = p_id_usuario_admin;
    if v_activo_admin is null or v_activo_admin <> true
       or v_rol_admin not in ('ENCARGADO', 'DESARROLLADOR')
       or v_persona_admin is null or v_persona_admin <> p_id_persona_admin then
        signal sqlstate '45000' set message_text = 'Solo un administrador activo puede administrar el personal';
    end if;
    if exists (
        select 1 from personal_atencion
         where nombre_completo = trim(p_nombre_completo)
           and id_persona <> p_id_persona_destino
    ) then
        signal sqlstate '45000' set message_text = 'Ya existe una persona con ese nombre';
    end if;
    if not exists (select 1 from personal_atencion where id_persona = p_id_persona_destino) then
        signal sqlstate '45000' set message_text = 'La persona no existe';
    end if;

    update personal_atencion
       set nombre_completo = trim(p_nombre_completo)
     where id_persona = p_id_persona_destino;
    update usuarios
       set nombre_completo = trim(p_nombre_completo)
     where id_persona = p_id_persona_destino;
end$$

create procedure sp_cambiar_estado_personal_atencion(
    in p_id_usuario_admin int unsigned,
    in p_id_persona_admin int unsigned,
    in p_id_persona_destino int unsigned,
    in p_activo boolean
)
main: begin
    declare v_activo_admin boolean;
    declare v_rol_admin varchar(15);
    declare v_persona_admin int unsigned;

    if p_id_persona_destino is null or p_activo is null then
        signal sqlstate '45000' set message_text = 'Faltan datos para cambiar el estado del personal';
    end if;
    select max(activo), max(rol), max(id_persona)
      into v_activo_admin, v_rol_admin, v_persona_admin
      from usuarios
     where id_usuario = p_id_usuario_admin;
    if v_activo_admin is null or v_activo_admin <> true
       or v_rol_admin not in ('ENCARGADO', 'DESARROLLADOR')
       or v_persona_admin is null or v_persona_admin <> p_id_persona_admin then
        signal sqlstate '45000' set message_text = 'Solo un administrador activo puede administrar el personal';
    end if;
    if p_activo = false and exists (
        select 1 from usuarios where id_persona = p_id_persona_destino and activo = true
    ) then
        signal sqlstate '45000' set message_text = 'No se puede desactivar personal ligado a una cuenta activa';
    end if;
    if not exists (select 1 from personal_atencion where id_persona = p_id_persona_destino) then
        signal sqlstate '45000' set message_text = 'La persona no existe';
    end if;

    update personal_atencion
       set activo = p_activo
     where id_persona = p_id_persona_destino;
end$$

delimiter ;

-- Permisos definidos centralmente en 07_permisos_plantilla.sql.
