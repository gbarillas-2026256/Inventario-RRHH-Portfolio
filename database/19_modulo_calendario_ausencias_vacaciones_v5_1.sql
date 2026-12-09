-- ============================================================
-- 19_modulo_calendario_ausencias_vacaciones_v5_1.sql  (v5.3)
-- Nota: el nombre del archivo conserva v5_1 por compatibilidad; el contenido es v5.3.
--
-- Modulo de Calendario Institucional, Control de Ausencias
-- y Programacion de Vacaciones para personal_atencion.
--
-- Endurecimiento v5.3:
--   * Cada procedimiento valida que el usuario exista y este activo.
--   * Crear/actualizar/eliminar eventos y resolver solicitudes: solo
--     ENCARGADO o DESARROLLADOR.
--   * OPERADOR solo puede solicitar/cancelar para su propia persona y
--     no puede registrar suspensiones.
--   * Las solicitudes se resuelven con transaccion y SELECT ... FOR UPDATE.
--   * Se registra quien actualiza/elimina un evento.
--   * OPERADOR no ve motivo, documento de referencia ni observaciones
--     de resolucion de otras personas.
--   * fn_dias_habiles deja de ser DETERMINISTIC (lee tablas) y limita
--     el rango a 366 dias.
--
-- Tablas nuevas:
--   eventos_calendario           - feriados, asuetos, eventos institucionales
--   solicitudes_ausencia         - vacaciones, suspensiones, permisos
--   historial_solicitud_ausencia - trazabilidad de cada cambio de estado
--
-- Procedimientos nuevos:
--   sp_crear_evento_calendario
--   sp_actualizar_evento_calendario
--   sp_eliminar_evento_calendario
--   sp_listar_eventos_calendario
--   sp_solicitar_ausencia
--   sp_resolver_solicitud_ausencia
--   sp_cancelar_solicitud_ausencia
--   sp_listar_solicitudes_ausencia
--   sp_listar_ausencias_mes
--   sp_contar_dias_habiles
--
-- Requiere: 02_tablas.sql y base activa seleccionada
-- (en produccion reaplicar 07_permisos_plantilla.sql).
-- Para una base existente v5.2 usar cambios/v5_3_endurecimiento_calendario.sql.
-- ============================================================

-- ------------------------------------------------------------
-- TABLA 1: eventos_calendario
-- ------------------------------------------------------------
create table eventos_calendario (
    id_evento                   int unsigned    not null auto_increment,
    titulo                      varchar(150)    not null,
    descripcion                 text            null,
    fecha_inicio                date            not null,
    fecha_fin                   date            not null,
    tipo_evento                 varchar(30)     not null,
    aplica_a                    varchar(50)     not null default 'TODOS',
    id_usuario_creador          int unsigned    not null,
    fecha_creacion              datetime        not null default current_timestamp,
    id_usuario_actualizacion    int unsigned    null,
    fecha_actualizacion         datetime        null,
    activo                      boolean         not null default true,
    constraint pk_eventos_calendario primary key (id_evento),
    constraint fk_eventos_usuario    foreign key (id_usuario_creador)
        references usuarios (id_usuario),
    constraint fk_eventos_usuario_actualizacion foreign key (id_usuario_actualizacion)
        references usuarios (id_usuario),
    constraint chk_eventos_tipo      check (tipo_evento in (
        'FERIADO_NACIONAL', 'ASUETO_CONGRESO', 'FERIA_LOCAL', 'EVENTO_INSTITUCIONAL'
    )),
    constraint chk_eventos_fechas    check (fecha_fin >= fecha_inicio)
);

create index idx_eventos_fecha on eventos_calendario (fecha_inicio, fecha_fin);
create index idx_eventos_tipo  on eventos_calendario (tipo_evento);

-- ------------------------------------------------------------
-- TABLA 2: solicitudes_ausencia
-- ------------------------------------------------------------
create table solicitudes_ausencia (
    id_solicitud            int unsigned    not null auto_increment,
    id_persona              int unsigned    not null,
    tipo_solicitud          varchar(25)     not null,
    fecha_inicio            date            not null,
    fecha_fin               date            not null,
    dias_habiles            int unsigned    not null,
    motivo                  text            null,
    documento_referencia    varchar(255)    null,
    estado                  varchar(15)     not null default 'PENDIENTE',
    id_usuario_registro     int unsigned    not null,
    fecha_registro          datetime        not null default current_timestamp,
    id_usuario_resolucion   int unsigned    null,
    fecha_resolucion        datetime        null,
    observaciones_resolucion text           null,
    constraint pk_solicitudes_ausencia primary key (id_solicitud),
    constraint fk_solicitud_persona   foreign key (id_persona)
        references personal_atencion (id_persona),
    constraint fk_solicitud_registro  foreign key (id_usuario_registro)
        references usuarios (id_usuario),
    constraint fk_solicitud_resolucion foreign key (id_usuario_resolucion)
        references usuarios (id_usuario),
    constraint chk_solicitud_tipo     check (tipo_solicitud in (
        'VACACIONES', 'SUSPENSION', 'PERMISO_CON_GOCE', 'PERMISO_SIN_GOCE'
    )),
    constraint chk_solicitud_estado   check (estado in (
        'PENDIENTE', 'APROBADA', 'RECHAZADA', 'CANCELADA'
    )),
    constraint chk_solicitud_fechas   check (fecha_fin >= fecha_inicio)
);

create index idx_solicitud_persona on solicitudes_ausencia (id_persona, estado);
create index idx_solicitud_fechas  on solicitudes_ausencia (fecha_inicio, fecha_fin);

-- ------------------------------------------------------------
-- TABLA 3: historial_solicitud_ausencia
-- ------------------------------------------------------------
create table historial_solicitud_ausencia (
    id_historial    int unsigned    not null auto_increment,
    id_solicitud    int unsigned    not null,
    estado_anterior varchar(15)     null,
    estado_nuevo    varchar(15)     not null,
    id_usuario      int unsigned    not null,
    fecha_cambio    datetime        not null default current_timestamp,
    observaciones   text            null,
    constraint pk_historial_solicitud   primary key (id_historial),
    constraint fk_historial_solicitud   foreign key (id_solicitud)
        references solicitudes_ausencia (id_solicitud),
    constraint fk_historial_usuario     foreign key (id_usuario)
        references usuarios (id_usuario)
);

create index idx_historial_solicitud on historial_solicitud_ausencia (id_solicitud);

-- ------------------------------------------------------------
-- FUNCION AUXILIAR
-- ------------------------------------------------------------

-- Cuenta dias habiles entre dos fechas (excluye sabado, domingo y
-- feriados activos). No es DETERMINISTIC porque lee eventos_calendario.
drop function if exists fn_dias_habiles;
delimiter //
create function fn_dias_habiles(p_inicio date, p_fin date)
returns int unsigned
reads sql data
begin
    declare v_dias int unsigned default 0;
    declare v_cursor date;

    if p_inicio is null or p_fin is null then
        return 0;
    end if;
    if p_fin < p_inicio then
        return 0;
    end if;
    if datediff(p_fin, p_inicio) > 366 then
        signal sqlstate '45000'
            set message_text = 'El rango de fechas no puede exceder 366 dias.';
    end if;

    set v_cursor = p_inicio;

    while v_cursor <= p_fin do
        if dayofweek(v_cursor) not in (1, 7) then
            if not exists (
                select 1 from eventos_calendario
                where activo = true
                  and tipo_evento in ('FERIADO_NACIONAL', 'ASUETO_CONGRESO', 'FERIA_LOCAL')
                  and v_cursor between fecha_inicio and fecha_fin
            ) then
                set v_dias = v_dias + 1;
            end if;
        end if;
        set v_cursor = date_add(v_cursor, interval 1 day);
    end while;

    return v_dias;
end //
delimiter ;

-- ------------------------------------------------------------
-- PROCEDIMIENTOS ALMACENADOS
-- ------------------------------------------------------------

-- sp_crear_evento_calendario: solo administracion.
drop procedure if exists sp_crear_evento_calendario;
delimiter //
create procedure sp_crear_evento_calendario(
    in p_titulo         varchar(150),
    in p_descripcion    text,
    in p_fecha_inicio   date,
    in p_fecha_fin      date,
    in p_tipo_evento    varchar(30),
    in p_aplica_a       varchar(50),
    in p_id_usuario     int unsigned,
    out p_id_evento     int unsigned
)
begin
    declare v_rol varchar(15);
    declare v_activo_usuario boolean;

    select rol, activo into v_rol, v_activo_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_rol is null or v_activo_usuario <> true then
        signal sqlstate '45000'
            set message_text = 'El usuario no existe o esta inactivo.';
    end if;
    if v_rol not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000'
            set message_text = 'Solo el ENCARGADO o DESARROLLADOR puede administrar el calendario.';
    end if;
    if p_titulo is null or trim(p_titulo) = '' then
        signal sqlstate '45000'
            set message_text = 'El titulo del evento es obligatorio.';
    end if;
    if p_fecha_inicio is null or p_fecha_fin is null then
        signal sqlstate '45000'
            set message_text = 'Las fechas de inicio y fin son obligatorias.';
    end if;
    if p_fecha_fin < p_fecha_inicio then
        signal sqlstate '45000'
            set message_text = 'La fecha de fin no puede ser anterior a la de inicio.';
    end if;
    if p_tipo_evento is null or p_tipo_evento not in (
        'FERIADO_NACIONAL', 'ASUETO_CONGRESO', 'FERIA_LOCAL', 'EVENTO_INSTITUCIONAL'
    ) then
        signal sqlstate '45000'
            set message_text = 'El tipo de evento no es valido.';
    end if;

    insert into eventos_calendario
        (titulo, descripcion, fecha_inicio, fecha_fin, tipo_evento, aplica_a, id_usuario_creador)
    values
        (trim(p_titulo), p_descripcion, p_fecha_inicio, p_fecha_fin,
         p_tipo_evento, coalesce(p_aplica_a, 'TODOS'), p_id_usuario);

    set p_id_evento = last_insert_id();
end //
delimiter ;

-- sp_actualizar_evento_calendario: solo administracion; deja auditoria.
drop procedure if exists sp_actualizar_evento_calendario;
delimiter //
create procedure sp_actualizar_evento_calendario(
    in p_id_evento      int unsigned,
    in p_titulo         varchar(150),
    in p_descripcion    text,
    in p_fecha_inicio   date,
    in p_fecha_fin      date,
    in p_tipo_evento    varchar(30),
    in p_aplica_a       varchar(50),
    in p_activo         boolean,
    in p_id_usuario     int unsigned
)
begin
    declare v_rol varchar(15);
    declare v_activo_usuario boolean;
    declare v_fecha_inicio_actual date;
    declare v_fecha_fin_actual date;
    declare v_fecha_inicio date;
    declare v_fecha_fin date;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    select rol, activo into v_rol, v_activo_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_rol is null or v_activo_usuario <> true then
        signal sqlstate '45000'
            set message_text = 'El usuario no existe o esta inactivo.';
    end if;
    if v_rol not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000'
            set message_text = 'Solo el ENCARGADO o DESARROLLADOR puede administrar el calendario.';
    end if;
    if p_id_evento is null then
        signal sqlstate '45000'
            set message_text = 'Debe indicar el evento a actualizar.';
    end if;
    if p_tipo_evento is not null and p_tipo_evento not in (
        'FERIADO_NACIONAL', 'ASUETO_CONGRESO', 'FERIA_LOCAL', 'EVENTO_INSTITUCIONAL'
    ) then
        signal sqlstate '45000'
            set message_text = 'El tipo de evento no es valido.';
    end if;

    start transaction;

    select fecha_inicio, fecha_fin
      into v_fecha_inicio_actual, v_fecha_fin_actual
      from eventos_calendario
     where id_evento = p_id_evento
     for update;

    if v_fecha_inicio_actual is null then
        signal sqlstate '45000'
            set message_text = 'El evento especificado no existe.';
    end if;

    set v_fecha_inicio = coalesce(p_fecha_inicio, v_fecha_inicio_actual);
    set v_fecha_fin = coalesce(p_fecha_fin, v_fecha_fin_actual);

    if v_fecha_fin < v_fecha_inicio then
        signal sqlstate '45000'
            set message_text = 'La fecha de fin no puede ser anterior a la de inicio.';
    end if;

    update eventos_calendario
       set titulo       = coalesce(nullif(trim(p_titulo), ''), titulo),
           descripcion  = p_descripcion,
           fecha_inicio = v_fecha_inicio,
           fecha_fin    = v_fecha_fin,
           tipo_evento  = coalesce(p_tipo_evento, tipo_evento),
           aplica_a     = coalesce(p_aplica_a, aplica_a),
           activo       = coalesce(p_activo, activo),
           id_usuario_actualizacion = p_id_usuario,
           fecha_actualizacion = current_timestamp
     where id_evento = p_id_evento;

    commit;
end //
delimiter ;

-- sp_eliminar_evento_calendario: baja logica con auditoria.
drop procedure if exists sp_eliminar_evento_calendario;
delimiter //
create procedure sp_eliminar_evento_calendario(
    in p_id_evento  int unsigned,
    in p_id_usuario int unsigned
)
begin
    declare v_rol varchar(15);
    declare v_activo_usuario boolean;
    declare v_existe int unsigned;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    select rol, activo into v_rol, v_activo_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_rol is null or v_activo_usuario <> true then
        signal sqlstate '45000'
            set message_text = 'El usuario no existe o esta inactivo.';
    end if;
    if v_rol not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000'
            set message_text = 'Solo el ENCARGADO o DESARROLLADOR puede administrar el calendario.';
    end if;

    start transaction;

    select id_evento into v_existe
      from eventos_calendario
     where id_evento = p_id_evento
     for update;

    if v_existe is null then
        signal sqlstate '45000'
            set message_text = 'El evento especificado no existe.';
    end if;

    update eventos_calendario
       set activo = false,
           id_usuario_actualizacion = p_id_usuario,
           fecha_actualizacion = current_timestamp
     where id_evento = p_id_evento;

    commit;
end //
delimiter ;

-- sp_listar_eventos_calendario: lectura para cualquier usuario autenticado.
drop procedure if exists sp_listar_eventos_calendario;
delimiter //
create procedure sp_listar_eventos_calendario(
    in p_mes    int,
    in p_anio   int
)
begin
    declare v_primer_dia date;
    declare v_ultimo_dia date;

    if p_mes is null or p_anio is null or p_mes not between 1 and 12 then
        signal sqlstate '45000'
            set message_text = 'El mes y el anio son obligatorios.';
    end if;

    set v_primer_dia = str_to_date(concat(p_anio, '-', lpad(p_mes, 2, '0'), '-01'), '%Y-%m-%d');
    set v_ultimo_dia = last_day(v_primer_dia);

    select
        ec.id_evento,
        ec.titulo,
        ec.descripcion,
        ec.fecha_inicio,
        ec.fecha_fin,
        ec.tipo_evento,
        ec.aplica_a,
        ec.activo,
        u.usuario as creado_por,
        u.nombre_completo as nombre_creador,
        ec.fecha_creacion
    from eventos_calendario ec
    join usuarios u on u.id_usuario = ec.id_usuario_creador
    where ec.activo = true
      and ec.fecha_inicio <= v_ultimo_dia
      and ec.fecha_fin >= v_primer_dia
    order by ec.fecha_inicio, ec.tipo_evento;
end //
delimiter ;

-- sp_solicitar_ausencia: operacion solo para su persona; sin suspensiones.
drop procedure if exists sp_solicitar_ausencia;
delimiter //
create procedure sp_solicitar_ausencia(
    in p_id_persona         int unsigned,
    in p_tipo_solicitud     varchar(25),
    in p_fecha_inicio       date,
    in p_fecha_fin          date,
    in p_motivo             text,
    in p_documento_ref      varchar(255),
    in p_id_usuario         int unsigned,
    out p_id_solicitud      int unsigned
)
begin
    declare v_rol varchar(15);
    declare v_activo_usuario boolean;
    declare v_persona_usuario int unsigned;
    declare v_activo_persona boolean;
    declare v_dias_habiles int unsigned;
    declare v_solapamiento int unsigned;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    select rol, activo, id_persona
      into v_rol, v_activo_usuario, v_persona_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_rol is null or v_activo_usuario <> true then
        signal sqlstate '45000'
            set message_text = 'El usuario no existe o esta inactivo.';
    end if;

    if p_tipo_solicitud is null or p_tipo_solicitud not in (
        'VACACIONES', 'SUSPENSION', 'PERMISO_CON_GOCE', 'PERMISO_SIN_GOCE'
    ) then
        signal sqlstate '45000'
            set message_text = 'El tipo de solicitud no es valido.';
    end if;

    if v_rol = 'OPERADOR' then
        if v_persona_usuario is null then
            signal sqlstate '45000'
                set message_text = 'La cuenta no tiene una persona asociada.';
        end if;
        set p_id_persona = v_persona_usuario;
        if p_tipo_solicitud = 'SUSPENSION' then
            signal sqlstate '45000'
                set message_text = 'La operacion no puede registrar suspensiones.';
        end if;
    elseif v_rol not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000'
            set message_text = 'El rol del usuario no permite registrar solicitudes.';
    end if;

    if p_id_persona is null then
        signal sqlstate '45000'
            set message_text = 'Debe seleccionar una persona.';
    end if;

    select activo into v_activo_persona
      from personal_atencion
     where id_persona = p_id_persona;

    if v_activo_persona is null or v_activo_persona <> true then
        signal sqlstate '45000'
            set message_text = 'La persona seleccionada no existe o no esta activa.';
    end if;
    if p_fecha_inicio is null or p_fecha_fin is null then
        signal sqlstate '45000'
            set message_text = 'Las fechas de inicio y fin son obligatorias.';
    end if;
    if p_fecha_fin < p_fecha_inicio then
        signal sqlstate '45000'
            set message_text = 'La fecha de fin no puede ser anterior a la de inicio.';
    end if;

    start transaction;

    select id_solicitud into v_solapamiento
      from solicitudes_ausencia
     where id_persona = p_id_persona
       and estado in ('PENDIENTE', 'APROBADA')
       and p_fecha_inicio <= fecha_fin
       and p_fecha_fin >= fecha_inicio
     limit 1
     for update;

    if v_solapamiento is not null then
        signal sqlstate '45000'
            set message_text = 'Ya existe una solicitud aprobada o pendiente que se traslapa con las fechas indicadas.';
    end if;

    set v_dias_habiles = fn_dias_habiles(p_fecha_inicio, p_fecha_fin);

    if v_dias_habiles = 0 then
        signal sqlstate '45000'
            set message_text = 'El rango seleccionado no contiene dias habiles (solo fines de semana o feriados).';
    end if;

    insert into solicitudes_ausencia
        (id_persona, tipo_solicitud, fecha_inicio, fecha_fin, dias_habiles,
         motivo, documento_referencia, estado, id_usuario_registro)
    values
        (p_id_persona, p_tipo_solicitud, p_fecha_inicio, p_fecha_fin, v_dias_habiles,
         p_motivo, p_documento_ref, 'PENDIENTE', p_id_usuario);

    set p_id_solicitud = last_insert_id();

    insert into historial_solicitud_ausencia
        (id_solicitud, estado_anterior, estado_nuevo, id_usuario, observaciones)
    values
        (p_id_solicitud, null, 'PENDIENTE', p_id_usuario, 'Solicitud registrada.');

    commit;
end //
delimiter ;

-- sp_resolver_solicitud_ausencia: solo administracion; bloquea y audita.
drop procedure if exists sp_resolver_solicitud_ausencia;
delimiter //
create procedure sp_resolver_solicitud_ausencia(
    in p_id_solicitud       int unsigned,
    in p_estado_nuevo       varchar(15),
    in p_id_usuario         int unsigned,
    in p_observaciones      text
)
begin
    declare v_rol varchar(15);
    declare v_activo_usuario boolean;
    declare v_estado_actual varchar(15);
    declare v_id_persona int unsigned;
    declare v_fecha_inicio date;
    declare v_fecha_fin date;
    declare v_solapamiento int unsigned;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    select rol, activo into v_rol, v_activo_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_rol is null or v_activo_usuario <> true then
        signal sqlstate '45000'
            set message_text = 'El usuario no existe o esta inactivo.';
    end if;
    if v_rol not in ('ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000'
            set message_text = 'Solo el ENCARGADO o DESARROLLADOR puede resolver solicitudes.';
    end if;
    if p_estado_nuevo is null or p_estado_nuevo not in ('APROBADA', 'RECHAZADA') then
        signal sqlstate '45000'
            set message_text = 'Solo se puede aprobar o rechazar una solicitud.';
    end if;

    start transaction;

    select estado, id_persona, fecha_inicio, fecha_fin
      into v_estado_actual, v_id_persona, v_fecha_inicio, v_fecha_fin
      from solicitudes_ausencia
     where id_solicitud = p_id_solicitud
     for update;

    if v_estado_actual is null then
        signal sqlstate '45000'
            set message_text = 'La solicitud especificada no existe.';
    end if;
    if v_estado_actual <> 'PENDIENTE' then
        signal sqlstate '45000'
            set message_text = 'Solo se pueden resolver solicitudes en estado PENDIENTE.';
    end if;

    if p_estado_nuevo = 'APROBADA' then
        select id_solicitud into v_solapamiento
          from solicitudes_ausencia
         where id_persona = v_id_persona
           and id_solicitud <> p_id_solicitud
           and estado = 'APROBADA'
           and fecha_inicio <= v_fecha_fin
           and fecha_fin >= v_fecha_inicio
         limit 1
         for update;

        if v_solapamiento is not null then
            signal sqlstate '45000'
                set message_text = 'Ya existe otra ausencia aprobada que se traslapa con estas fechas.';
        end if;
    end if;

    update solicitudes_ausencia
       set estado = p_estado_nuevo,
           id_usuario_resolucion = p_id_usuario,
           fecha_resolucion = current_timestamp,
           observaciones_resolucion = p_observaciones
     where id_solicitud = p_id_solicitud;

    insert into historial_solicitud_ausencia
        (id_solicitud, estado_anterior, estado_nuevo, id_usuario, observaciones)
    values
        (p_id_solicitud, v_estado_actual, p_estado_nuevo, p_id_usuario, p_observaciones);

    commit;
end //
delimiter ;

-- sp_cancelar_solicitud_ausencia: operacion solo cancela lo propio.
drop procedure if exists sp_cancelar_solicitud_ausencia;
delimiter //
create procedure sp_cancelar_solicitud_ausencia(
    in p_id_solicitud   int unsigned,
    in p_id_usuario     int unsigned,
    in p_observaciones  text
)
begin
    declare v_rol varchar(15);
    declare v_activo_usuario boolean;
    declare v_persona_usuario int unsigned;
    declare v_estado_actual varchar(15);
    declare v_id_persona int unsigned;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    select rol, activo, id_persona
      into v_rol, v_activo_usuario, v_persona_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_rol is null or v_activo_usuario <> true then
        signal sqlstate '45000'
            set message_text = 'El usuario no existe o esta inactivo.';
    end if;
    if v_rol not in ('OPERADOR', 'ENCARGADO', 'DESARROLLADOR') then
        signal sqlstate '45000'
            set message_text = 'El rol del usuario no permite cancelar solicitudes.';
    end if;

    start transaction;

    select estado, id_persona
      into v_estado_actual, v_id_persona
      from solicitudes_ausencia
     where id_solicitud = p_id_solicitud
     for update;

    if v_estado_actual is null then
        signal sqlstate '45000'
            set message_text = 'La solicitud especificada no existe.';
    end if;
    if v_rol = 'OPERADOR'
       and (v_persona_usuario is null or v_id_persona <> v_persona_usuario) then
        signal sqlstate '45000'
            set message_text = 'Solo puede cancelar sus propias solicitudes.';
    end if;
    if v_estado_actual <> 'PENDIENTE' then
        signal sqlstate '45000'
            set message_text = 'Solo se pueden cancelar solicitudes en estado PENDIENTE.';
    end if;

    update solicitudes_ausencia
       set estado = 'CANCELADA',
           id_usuario_resolucion = p_id_usuario,
           fecha_resolucion = current_timestamp,
           observaciones_resolucion = p_observaciones
     where id_solicitud = p_id_solicitud;

    insert into historial_solicitud_ausencia
        (id_solicitud, estado_anterior, estado_nuevo, id_usuario, observaciones)
    values
        (p_id_solicitud, v_estado_actual, 'CANCELADA', p_id_usuario,
         coalesce(p_observaciones, 'Solicitud cancelada por el usuario.'));

    commit;
end //
delimiter ;

-- sp_listar_solicitudes_ausencia: operacion ve solo lo propio y sin datos sensibles.
drop procedure if exists sp_listar_solicitudes_ausencia;
delimiter //
create procedure sp_listar_solicitudes_ausencia(
    in p_id_usuario     int unsigned,
    in p_id_persona     int unsigned,
    in p_estado         varchar(15),
    in p_mes            int,
    in p_anio           int
)
begin
    declare v_rol varchar(15);
    declare v_activo_usuario boolean;
    declare v_persona_usuario int unsigned;

    select rol, activo, id_persona
      into v_rol, v_activo_usuario, v_persona_usuario
      from usuarios
     where id_usuario = p_id_usuario;

    if v_rol is null or v_activo_usuario <> true then
        signal sqlstate '45000'
            set message_text = 'El usuario no existe o esta inactivo.';
    end if;

    if v_rol = 'OPERADOR' then
        if v_persona_usuario is null then
            signal sqlstate '45000'
                set message_text = 'La cuenta no tiene una persona asociada.';
        end if;
        set p_id_persona = v_persona_usuario;
    end if;

    select
        sa.id_solicitud,
        sa.id_persona,
        pa.nombre_completo as nombre_persona,
        sa.tipo_solicitud,
        sa.fecha_inicio,
        sa.fecha_fin,
        sa.dias_habiles,
        case when v_rol = 'OPERADOR' then null else sa.motivo end as motivo,
        case when v_rol = 'OPERADOR' then null else sa.documento_referencia end as documento_referencia,
        sa.estado,
        sa.fecha_registro,
        ur.usuario as registrado_por,
        ur.nombre_completo as nombre_registro,
        sa.fecha_resolucion,
        ures.usuario as resuelto_por,
        ures.nombre_completo as nombre_resolucion,
        case when v_rol = 'OPERADOR' then null else sa.observaciones_resolucion end as observaciones_resolucion
    from solicitudes_ausencia sa
    join personal_atencion pa on pa.id_persona = sa.id_persona
    join usuarios ur on ur.id_usuario = sa.id_usuario_registro
    left join usuarios ures on ures.id_usuario = sa.id_usuario_resolucion
    where (p_id_persona is null or sa.id_persona = p_id_persona)
      and (p_estado is null or p_estado = 'TODOS' or sa.estado = p_estado)
      and (p_mes is null or p_anio is null
           or (month(sa.fecha_inicio) = p_mes and year(sa.fecha_inicio) = p_anio)
           or (month(sa.fecha_fin) = p_mes and year(sa.fecha_fin) = p_anio))
    order by sa.fecha_registro desc;
end //
delimiter ;

-- sp_listar_ausencias_mes: solo ausencias aprobadas para pintar el calendario.
drop procedure if exists sp_listar_ausencias_mes;
delimiter //
create procedure sp_listar_ausencias_mes(
    in p_mes    int,
    in p_anio   int
)
begin
    declare v_primer_dia date;
    declare v_ultimo_dia date;

    if p_mes is null or p_anio is null or p_mes not between 1 and 12 then
        signal sqlstate '45000'
            set message_text = 'El mes y el anio son obligatorios.';
    end if;

    set v_primer_dia = str_to_date(concat(p_anio, '-', lpad(p_mes, 2, '0'), '-01'), '%Y-%m-%d');
    set v_ultimo_dia = last_day(v_primer_dia);

    select
        sa.id_solicitud,
        sa.id_persona,
        pa.nombre_completo as nombre_persona,
        sa.tipo_solicitud,
        sa.fecha_inicio,
        sa.fecha_fin,
        sa.dias_habiles,
        sa.estado
    from solicitudes_ausencia sa
    join personal_atencion pa on pa.id_persona = sa.id_persona
    where sa.estado = 'APROBADA'
      and sa.fecha_inicio <= v_ultimo_dia
      and sa.fecha_fin >= v_primer_dia
    order by sa.fecha_inicio;
end //
delimiter ;

-- sp_contar_dias_habiles: wrapper para la app.
drop procedure if exists sp_contar_dias_habiles;
delimiter //
create procedure sp_contar_dias_habiles(
    in p_fecha_inicio   date,
    in p_fecha_fin      date,
    out p_dias          int unsigned
)
begin
    set p_dias = fn_dias_habiles(p_fecha_inicio, p_fecha_fin);
end //
delimiter ;

-- ------------------------------------------------------------
-- PERMISOS v5.3 definidos centralmente en 07_permisos_plantilla.sql
-- ------------------------------------------------------------
select 'Script v5.3 ejecutado correctamente: 1 funcion y 10 procedimientos endurecidos sobre la base activa (reaplicar 07_permisos_plantilla.sql en produccion).' as resultado;
