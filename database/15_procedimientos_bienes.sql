-- ============================================================
-- 15_procedimientos_bienes.sql
-- Procedimientos operativos para el control y verificación física
-- de los 60 bienes patrimoniales asignados al resguardo de RR.HH.
-- Se ejecuta sobre la base activa; en produccion reaplicar 07_permisos_plantilla.sql.
-- ============================================================

drop procedure if exists sp_verificar_bien;
drop procedure if exists sp_listar_historial_verificaciones_bien;
drop procedure if exists sp_listar_reportes_falta_activos;

delimiter $$

-- Registra una verificación física de un bien patrimonial.
-- Si es ENCONTRADO: exige estado físico (EN_CAJA, BUEN_ESTADO, REGULAR, MAL_ESTADO).
-- Si es FALTANTE: enlaza un reporte FALTA existente o crea automáticamente uno nuevo.
create procedure sp_verificar_bien(
    in  p_id_usuario             int unsigned,
    in  p_id_persona             int unsigned,
    in  p_no_bien                varchar(20),
    in  p_verificacion           varchar(10),
    in  p_estado_fisico          varchar(15),
    in  p_observaciones          varchar(255),
    in  p_id_reporte_existente   int unsigned,
    out p_id_verificacion        int unsigned,
    out p_id_reporte_asignado    int unsigned
)
main: begin
    declare v_activo_usuario boolean;
    declare v_persona_usuario int unsigned;
    declare v_activo_persona boolean;
    declare v_existe_bien boolean;
    declare v_denominacion varchar(80);
    declare v_tipo_rep varchar(20);
    declare v_nuevo_reporte int unsigned;
    declare v_id_reporte_final int unsigned default null;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    set p_id_verificacion = null;
    set p_id_reporte_asignado = null;

    if p_no_bien is null or char_length(trim(p_no_bien)) = 0 then
        signal sqlstate '45000' set message_text = 'El número de bien es obligatorio';
    end if;

    if p_verificacion not in ('ENCONTRADO', 'FALTANTE') then
        signal sqlstate '45000' set message_text = 'La verificación debe ser ENCONTRADO o FALTANTE';
    end if;

    start transaction;

    -- Validar usuario activo
    select max(activo), max(id_persona)
      into v_activo_usuario, v_persona_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario verificador no existe o está inactivo';
    end if;

    -- Validar persona activa
    select max(activo)
      into v_activo_persona
      from personal_atencion
     where id_persona = p_id_persona;

    if v_activo_persona is null or v_activo_persona <> true then
        signal sqlstate '45000' set message_text = 'La persona responsable no existe o está inactiva';
    end if;

    if v_persona_usuario is not null and v_persona_usuario <> p_id_persona then
        signal sqlstate '45000' set message_text = 'El usuario está ligado a otra persona de atención';
    end if;

    -- Validar existencia del bien
    select denominacion
      into v_denominacion
      from bienes
     where no_bien = trim(p_no_bien);

    if v_denominacion is null then
        signal sqlstate '45000' set message_text = 'El bien patrimonial especificado no existe';
    end if;

    -- Validaciones específicas de ENCONTRADO / FALTANTE
    if p_verificacion = 'ENCONTRADO' then
        if p_estado_fisico is null or p_estado_fisico not in ('EN_CAJA', 'BUEN_ESTADO', 'REGULAR', 'MAL_ESTADO') then
            signal sqlstate '45000' set message_text = 'Un bien ENCONTRADO requiere estado físico (EN_CAJA, BUEN_ESTADO, REGULAR o MAL_ESTADO)';
        end if;
        set v_id_reporte_final = null;
    else
        -- FALTANTE
        set p_estado_fisico = null;

        if p_id_reporte_existente is not null then
            select tipo_reporte into v_tipo_rep from reportes where id_reporte = p_id_reporte_existente;
            if v_tipo_rep is null or v_tipo_rep <> 'FALTA' then
                signal sqlstate '45000' set message_text = 'El reporte enlazado a un bien faltante debe ser de tipo FALTA';
            end if;
            set v_id_reporte_final = p_id_reporte_existente;
        else
            -- Crear automáticamente el reporte tipo FALTA
            insert into reportes (id_emisor, tipo_reporte, titulo, descripcion, estado)
            values (
                p_id_usuario,
                'FALTA',
                concat('Bien faltante: ', trim(p_no_bien), ' - ', v_denominacion),
                coalesce(nullif(trim(p_observaciones), ''), 'Bien no localizado durante la verificación física de resguardo'),
                'PENDIENTE'
            );
            set v_nuevo_reporte = last_insert_id();

            insert into historial_reporte (id_reporte, estado_anterior, estado_nuevo, id_usuario, comentario)
            values (v_nuevo_reporte, null, 'PENDIENTE', p_id_usuario, 'Apertura automática de reporte por bien faltante');

            set v_id_reporte_final = v_nuevo_reporte;
        end if;
    end if;

    -- Insertar en verificaciones_bien
    insert into verificaciones_bien
        (no_bien, id_usuario, id_persona, verificacion, estado_fisico, observaciones, id_reporte)
    values
        (trim(p_no_bien), p_id_usuario, p_id_persona, p_verificacion, p_estado_fisico,
         nullif(trim(p_observaciones), ''), v_id_reporte_final);

    set p_id_verificacion = last_insert_id();
    set p_id_reporte_asignado = v_id_reporte_final;

    commit;
end$$

-- Lista el historial cronológico de revisiones de un bien específico
create procedure sp_listar_historial_verificaciones_bien(
    in p_no_bien varchar(20)
)
begin
    select vb.id_verificacion,
           vb.fecha_verificacion,
           vb.verificacion,
           vb.estado_fisico,
           vb.observaciones,
           vb.id_reporte,
           u.usuario as usuario_registro,
           pa.nombre_completo as persona_verifico
      from verificaciones_bien vb
      join usuarios u on u.id_usuario = vb.id_usuario
      join personal_atencion pa on pa.id_persona = vb.id_persona
     where vb.no_bien = trim(p_no_bien)
     order by vb.fecha_verificacion desc, vb.id_verificacion desc;
end$$

-- Lista reportes de tipo FALTA activos (PENDIENTE u OBSERVADO)
create procedure sp_listar_reportes_falta_activos()
begin
    select id_reporte, titulo, estado, fecha_envio
      from reportes
     where tipo_reporte = 'FALTA'
       and estado in ('PENDIENTE', 'OBSERVADO')
     order by fecha_envio desc;
end$$

delimiter ;

-- Permisos definidos centralmente en 07_permisos_plantilla.sql.
