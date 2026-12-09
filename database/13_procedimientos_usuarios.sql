-- ============================================================
-- 13_procedimientos_usuarios.sql  (v5)
-- Usuarios de negocio y autenticacion. Java genera y verifica
-- BCrypt; MySQL nunca recibe una contrasena en texto plano.
-- Toda cuenta queda ligada a una persona de atencion.
-- Se ejecuta sobre la base activa; en produccion reaplicar 07_permisos_plantilla.sql.
-- ============================================================

drop procedure if exists sp_crear_primer_administrador;
drop procedure if exists sp_obtener_credenciales;
drop procedure if exists sp_crear_usuario;
drop procedure if exists sp_cambiar_clave;
drop procedure if exists sp_actualizar_usuario;
drop procedure if exists sp_cambiar_estado_usuario;
drop procedure if exists sp_listar_usuarios;
drop function if exists fn_administrador_activo_id;

delimiter $$

-- Solo funciona una vez: crea el primer usuario real y desactiva
-- la identidad tecnica carga_inicial dentro de la misma transaccion.
create procedure sp_crear_primer_administrador(
    in  p_nombre_completo varchar(100),
    in  p_usuario         varchar(25),
    in  p_password_hash   varchar(255),
    out p_id_usuario      int unsigned
)
main: begin
    declare v_id_persona_inicial int unsigned;
    declare v_usuarios_reales int unsigned;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    set p_id_usuario = null;
    if p_nombre_completo is null or char_length(trim(p_nombre_completo)) = 0 or char_length(trim(p_nombre_completo)) > 100
       or p_usuario is null or trim(p_usuario) not regexp '^[A-Za-z0-9._-]{3,25}$'
       or p_password_hash is null
       or trim(p_password_hash) not regexp '^[$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}$'
       or cast(substring(trim(p_password_hash), 5, 2) as unsigned) < 12 then
        signal sqlstate '45000' set message_text = 'El administrador inicial requiere nombre, usuario valido y hash BCrypt de costo 12 o mayor';
    end if;

    start transaction;
    select count(*) into v_usuarios_reales
      from usuarios
     where usuario <> 'carga_inicial';
    if v_usuarios_reales <> 0 then
        signal sqlstate '45000' set message_text = 'El administrador inicial ya fue creado';
    end if;

    select id_persona into v_id_persona_inicial
      from usuarios
     where usuario = 'carga_inicial'
       and activo = true
     for update;
    if v_id_persona_inicial is null then
        signal sqlstate '45000' set message_text = 'No existe una identidad inicial activa para completar la configuracion';
    end if;

    if exists (select 1 from usuarios where usuario = trim(p_usuario)) then
        signal sqlstate '45000' set message_text = 'El nombre de usuario ya existe';
    end if;
    if exists (select 1 from personal_atencion where nombre_completo = trim(p_nombre_completo)) then
        signal sqlstate '45000' set message_text = 'Ya existe una persona de atencion con ese nombre';
    end if;

    insert into personal_atencion (nombre_completo)
    values (trim(p_nombre_completo));

    insert into usuarios
        (usuario, password_hash, nombre_completo, id_persona, rol, activo)
    values
        (trim(p_usuario), trim(p_password_hash), trim(p_nombre_completo), last_insert_id(), 'DESARROLLADOR', true);
    set p_id_usuario = last_insert_id();

    update usuarios
       set activo = false
     where usuario = 'carga_inicial';
    update personal_atencion
       set activo = false
     where id_persona = v_id_persona_inicial;

    commit;
end$$

-- Devuelve solo el hash y los datos minimos de un usuario activo.
-- Java compara la contrasena contra este hash con BCrypt.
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

-- Crea una cuenta individual y su ficha de personal en una sola transaccion.
-- ENCARGADO o DESARROLLADOR abre esta accion; la trabajadora puede elegir
-- su usuario y clave frente a la persona administradora.
create procedure sp_crear_usuario(
    in  p_id_usuario_admin int unsigned,
    in  p_id_persona_admin int unsigned,
    in  p_nombre_completo  varchar(100),
    in  p_usuario          varchar(25),
    in  p_password_hash    varchar(255),
    in  p_rol              varchar(15),
    out p_id_usuario_nuevo int unsigned
)
main: begin
    declare v_activo_admin boolean;
    declare v_rol_admin varchar(15);
    declare v_persona_admin int unsigned;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    set p_id_usuario_nuevo = null;
    if p_nombre_completo is null or char_length(trim(p_nombre_completo)) = 0 or char_length(trim(p_nombre_completo)) > 100
       or p_usuario is null or trim(p_usuario) not regexp '^[A-Za-z0-9._-]{3,25}$'
       or p_password_hash is null
       or trim(p_password_hash) not regexp '^[$]2[aby][$][0-9]{2}[$][./A-Za-z0-9]{53}$'
       or cast(substring(trim(p_password_hash), 5, 2) as unsigned) < 12
       or p_rol is null or p_rol not in ('OPERADOR', 'ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'El usuario requiere nombre, usuario valido, rol y hash BCrypt de costo 12 o mayor';
    end if;

    start transaction;
    select max(activo), max(rol), max(id_persona)
      into v_activo_admin, v_rol_admin, v_persona_admin
      from usuarios
     where id_usuario = p_id_usuario_admin;
    if v_activo_admin is null or v_activo_admin <> true
       or v_rol_admin not in ('ENCARGADO', 'DESARROLLADOR')
       or v_persona_admin <> p_id_persona_admin then
        signal sqlstate '45000' set message_text = 'Solo un administrador activo puede crear usuarios';
    end if;
    if exists (select 1 from personal_atencion where id_persona = p_id_persona_admin and activo = false) then
        signal sqlstate '45000' set message_text = 'La persona administradora esta inactiva';
    end if;
    if exists (select 1 from usuarios where usuario = trim(p_usuario)) then
        signal sqlstate '45000' set message_text = 'El nombre de usuario ya existe';
    end if;
    if exists (select 1 from personal_atencion where nombre_completo = trim(p_nombre_completo)) then
        signal sqlstate '45000' set message_text = 'Ya existe una persona de atencion con ese nombre';
    end if;

    insert into personal_atencion (nombre_completo)
    values (trim(p_nombre_completo));
    insert into usuarios
        (usuario, password_hash, nombre_completo, id_persona, rol, activo)
    values
        (trim(p_usuario), trim(p_password_hash), trim(p_nombre_completo), last_insert_id(), p_rol, true);
    set p_id_usuario_nuevo = last_insert_id();

    commit;
end$$

-- Administracion restablece una clave validando al administrador que ejecuta la accion.
-- OPERADOR no recibe este permiso ni en BD ni en la capa Java.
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

-- Corrige usuario y rol sin borrar historial. El nombre se actualiza con
-- sp_actualizar_personal_atencion para conservar una sola fuente de verdad.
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

-- No se borran cuentas. Un administrador no puede desactivar su
-- propia cuenta ni dejar el sistema sin ENCARGADO/DESARROLLADOR activo.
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

-- Lista administrativa: nunca expone password_hash.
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

-- Diagnostico: devuelve el id del primer administrador activo (0 si no hay).
-- No expone nombres ni hashes. Lo usan ReportesTest y la prueba T5.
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

-- Permisos definidos centralmente en 07_permisos_plantilla.sql (y cambios/v5_2_endurecimiento_permisos_y_clave.sql).
