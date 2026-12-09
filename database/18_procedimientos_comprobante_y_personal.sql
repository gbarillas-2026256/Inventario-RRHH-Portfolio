-- ============================================================
-- 18_procedimientos_comprobante_y_personal.sql
-- 1. Obtener imagen/documento de comprobante firmado de una visita
-- 2. Listar todo el personal de atención (activos e inactivos) para administración
-- Se ejecuta sobre la base activa; en produccion reaplicar 07_permisos_plantilla.sql.
-- ============================================================

drop procedure if exists sp_obtener_comprobante_visita;
drop procedure if exists sp_listar_todo_personal_atencion;

delimiter $$

-- 1. Obtiene la imagen del comprobante firmado de una visita
create procedure sp_obtener_comprobante_visita(
    in p_id_visita int unsigned
)
main: begin
    if p_id_visita is null then
        signal sqlstate '45000' set message_text = 'El ID de visita es obligatorio';
    end if;

    select id_documento,
           id_visita,
           nombre_archivo,
           tipo_mime,
           tamano_bytes,
           hash_sha256,
           imagen,
           fecha_subida
      from visita_documento
     where id_visita = p_id_visita
     order by id_documento desc
     limit 1;
end$$

-- 2. Lista todo el personal de atención (activos e inactivos) con su estado
create procedure sp_listar_todo_personal_atencion(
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
     where id_usuario = p_id_usuario_admin;

    if v_activo_admin is null or v_activo_admin <> true
       or v_rol_admin not in ('ENCARGADO', 'DESARROLLADOR')
       or v_persona_admin is null or v_persona_admin <> p_id_persona_admin then
        signal sqlstate '45000' set message_text = 'Solo un administrador activo puede listar el catálogo de personal';
    end if;

    select pa.id_persona,
           pa.nombre_completo,
           pa.activo,
           exists (select 1 from usuarios u where u.id_persona = pa.id_persona and u.activo = true) as tiene_cuenta_activa
      from personal_atencion pa
     order by pa.activo desc, pa.nombre_completo asc;
end$$

delimiter ;

-- Permisos definidos centralmente en 07_permisos_plantilla.sql.
