-- ============================================================
-- 16_procedimientos_reportes.sql
-- Gestión del flujo formal de reportes de auditoría e incidencias
-- Estados: PENDIENTE -> OBSERVADO -> PENDIENTE -> APROBADO (Cerrado)
-- Se ejecuta sobre la base activa; en produccion reaplicar 07_permisos_plantilla.sql.
-- ============================================================

drop procedure if exists sp_crear_reporte;
drop procedure if exists sp_cambiar_estado_reporte;
drop procedure if exists sp_listar_reportes;
drop procedure if exists sp_listar_historial_reporte;
drop procedure if exists sp_reabrir_reporte_observado;

delimiter $$

-- 1. Alta de un nuevo reporte en estado PENDIENTE con su historial inicial
create procedure sp_crear_reporte(
    in  p_id_usuario      int unsigned,
    in  p_tipo_reporte    varchar(20),
    in  p_titulo          varchar(120),
    in  p_descripcion     varchar(1000),
    in  p_periodo_inicio  date,
    in  p_periodo_fin     date,
    out p_id_reporte      int unsigned
)
main: begin
    declare v_activo_usuario boolean;
    declare v_nuevo_id int unsigned;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    set p_id_reporte = null;

    if p_tipo_reporte not in ('DIARIO', 'MENSUAL', 'FALLA', 'FALTA', 'OTRO') then
        signal sqlstate '45000' set message_text = 'El tipo de reporte debe ser DIARIO, MENSUAL, FALLA, FALTA u OTRO';
    end if;

    if p_titulo is null or char_length(trim(p_titulo)) = 0 then
        signal sqlstate '45000' set message_text = 'El título del reporte es obligatorio';
    end if;

    if char_length(trim(p_titulo)) > 120 then
        signal sqlstate '45000' set message_text = 'El título no puede superar los 120 caracteres';
    end if;

    if p_tipo_reporte in ('DIARIO', 'MENSUAL') and (p_periodo_inicio is null or p_periodo_fin is null) then
        signal sqlstate '45000' set message_text = 'Los reportes periódicos (DIARIO y MENSUAL) exigen fechas de inicio y fin';
    end if;

    if p_tipo_reporte = 'DIARIO' and p_periodo_inicio <> p_periodo_fin then
        signal sqlstate '45000' set message_text = 'Un reporte DIARIO debe tener la misma fecha de inicio y fin';
    end if;

    if p_periodo_inicio is not null and p_periodo_fin is not null and p_periodo_fin < p_periodo_inicio then
        signal sqlstate '45000' set message_text = 'La fecha de fin no puede ser anterior a la fecha de inicio';
    end if;

    start transaction;

    -- Validar usuario emisor activo
    select max(activo) into v_activo_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario emisor no existe o está inactivo';
    end if;

    insert into reportes
        (id_emisor, tipo_reporte, titulo, descripcion, periodo_inicio, periodo_fin, estado)
    values
        (p_id_usuario, p_tipo_reporte, trim(p_titulo), nullif(trim(p_descripcion), ''),
         p_periodo_inicio, p_periodo_fin, 'PENDIENTE');

    set v_nuevo_id = last_insert_id();

    insert into historial_reporte
        (id_reporte, estado_anterior, estado_nuevo, id_usuario, comentario)
    values
        (v_nuevo_id, null, 'PENDIENTE', p_id_usuario, 'Apertura inicial del reporte');

    set p_id_reporte = v_nuevo_id;

    commit;
end$$

-- 2. Transición de estado por un administrador: PENDIENTE -> OBSERVADO o APROBADO
create procedure sp_cambiar_estado_reporte(
    in p_id_usuario_admin int unsigned,
    in p_id_reporte       int unsigned,
    in p_nuevo_estado     varchar(15),
    in p_comentario       varchar(255)
)
main: begin
    declare v_activo_admin boolean;
    declare v_rol_admin varchar(15);
    declare v_estado_actual varchar(15);

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    if p_nuevo_estado not in ('OBSERVADO', 'APROBADO') then
        signal sqlstate '45000' set message_text = 'El nuevo estado debe ser OBSERVADO o APROBADO';
    end if;

    if p_nuevo_estado = 'OBSERVADO' and (p_comentario is null or char_length(trim(p_comentario)) = 0) then
        signal sqlstate '45000' set message_text = 'Para pasar un reporte a OBSERVADO es obligatorio ingresar un comentario o justificación';
    end if;

    start transaction;

    -- Validar permisos de administrador (ENCARGADO o DESARROLLADOR)
    select max(activo), max(rol)
      into v_activo_admin, v_rol_admin
      from usuarios
     where id_usuario = p_id_usuario_admin;

    if v_activo_admin is null or v_activo_admin <> true then
        signal sqlstate '45000' set message_text = 'El usuario administrador no existe o está inactivo';
    end if;

    if v_rol_admin not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000' set message_text = 'Solo un usuario con rol ENCARGADO o DESARROLLADOR puede aprobar u observar reportes';
    end if;

    -- Obtener estado actual
    select estado
      into v_estado_actual
      from reportes
     where id_reporte = p_id_reporte
       for update;

    if v_estado_actual is null then
        signal sqlstate '45000' set message_text = 'El reporte especificado no existe';
    end if;

    if v_estado_actual = 'APROBADO' then
        signal sqlstate '45000' set message_text = 'El reporte ya se encuentra APROBADO y cerrado, no puede modificarse';
    end if;

    if v_estado_actual <> 'PENDIENTE' then
        signal sqlstate '45000' set message_text = 'Solo se pueden aprobar u observar reportes que estén en estado PENDIENTE';
    end if;

    -- Actualizar estado en reportes
    update reportes
       set estado = p_nuevo_estado
     where id_reporte = p_id_reporte;

    -- Asentar en historial
    insert into historial_reporte
        (id_reporte, estado_anterior, estado_nuevo, id_usuario, comentario)
    values
        (p_id_reporte, v_estado_actual, p_nuevo_estado, p_id_usuario_admin, nullif(trim(p_comentario), ''));

    commit;
end$$

-- 3. Reabrir un reporte OBSERVADO corrigiéndolo y devolviéndolo a PENDIENTE
create procedure sp_reabrir_reporte_observado(
    in p_id_usuario int unsigned,
    in p_id_reporte int unsigned,
    in p_comentario varchar(255)
)
main: begin
    declare v_activo_usuario boolean;
    declare v_estado_actual varchar(15);

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    if p_comentario is null or char_length(trim(p_comentario)) = 0 then
        signal sqlstate '45000' set message_text = 'Debe ingresar un comentario indicando la corrección realizada';
    end if;

    start transaction;

    select max(activo) into v_activo_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario no existe o está inactivo';
    end if;

    select estado into v_estado_actual
      from reportes
     where id_reporte = p_id_reporte
       for update;

    if v_estado_actual is null then
        signal sqlstate '45000' set message_text = 'El reporte especificado no existe';
    end if;

    if v_estado_actual <> 'OBSERVADO' then
        signal sqlstate '45000' set message_text = 'Solo se pueden corregir y reabrir reportes que estén en estado OBSERVADO';
    end if;

    update reportes
       set estado = 'PENDIENTE'
     where id_reporte = p_id_reporte;

    insert into historial_reporte
        (id_reporte, estado_anterior, estado_nuevo, id_usuario, comentario)
    values
        (p_id_reporte, 'OBSERVADO', 'PENDIENTE', p_id_usuario, trim(p_comentario));

    commit;
end$$

-- 4. Listar reportes con filtros por estado, tipo y búsqueda
create procedure sp_listar_reportes(
    in p_estado_filtro varchar(15),
    in p_tipo_filtro   varchar(20),
    in p_busqueda      varchar(100)
)
begin
    select r.id_reporte,
           r.tipo_reporte,
           r.titulo,
           r.descripcion,
           r.periodo_inicio,
           r.periodo_fin,
           r.estado,
           r.fecha_envio,
           u.usuario as emisor,
           pa.nombre_completo as nombre_emisor,
           (select count(*) from historial_reporte h where h.id_reporte = r.id_reporte) as total_cambios
      from reportes r
      join usuarios u on u.id_usuario = r.id_emisor
      left join personal_atencion pa on pa.id_persona = u.id_persona
     where (coalesce(char_length(trim(p_estado_filtro)), 0) = 0 or p_estado_filtro = 'TODOS' or r.estado = trim(p_estado_filtro))
       and (coalesce(char_length(trim(p_tipo_filtro)), 0) = 0 or p_tipo_filtro = 'TODOS' or r.tipo_reporte = trim(p_tipo_filtro))
       and (coalesce(char_length(trim(p_busqueda)), 0) = 0
            or r.id_reporte = trim(p_busqueda)
            or r.titulo like concat('%', trim(p_busqueda), '%')
            or r.descripcion like concat('%', trim(p_busqueda), '%')
            or u.usuario like concat('%', trim(p_busqueda), '%'))
     order by (r.estado = 'PENDIENTE') desc, (r.estado = 'OBSERVADO') desc, r.fecha_envio desc;
end$$

-- 5. Listar el historial de trazabilidad de un reporte
create procedure sp_listar_historial_reporte(
    in p_id_reporte int unsigned
)
begin
    select h.id_historial,
           h.id_reporte,
           h.estado_anterior,
           h.estado_nuevo,
           h.comentario,
           h.fecha_cambio,
           u.usuario,
           u.rol as rol_usuario,
           pa.nombre_completo as nombre_usuario
      from historial_reporte h
      join usuarios u on u.id_usuario = h.id_usuario
      left join personal_atencion pa on pa.id_persona = u.id_persona
     where h.id_reporte = p_id_reporte
     order by h.fecha_cambio asc, h.id_historial asc;
end$$

delimiter ;

-- Permisos definidos centralmente en 07_permisos_plantilla.sql (y cambios/v5_2_endurecimiento_permisos_y_clave.sql).
-- Operación puede crear, listar, consultar historial y reabrir observados; solo administración aprueba u observa.
