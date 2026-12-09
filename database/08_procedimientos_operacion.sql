-- ============================================================
-- 08_procedimientos_operacion.sql (v4.4)
-- Requiere v4.4: carnet_emitido, mermas y kardex.MERMA.
-- Se ejecuta UNA vez con una cuenta administradora, sobre la base activa.
-- Recrea estas rutinas al actualizar su firma. Reaplicar 07_permisos_plantilla.sql
-- despues de ejecutarlo sobre una instalacion existente.
-- ============================================================

drop procedure if exists sp_registrar_visita;
drop procedure if exists sp_registrar_merma;
drop procedure if exists sp_adjuntar_comprobante;
drop procedure if exists sp_buscar_visitas;

delimiter $$

-- Registra una visita completa y todas sus lineas como una sola transaccion.
-- p_lineas es un arreglo JSON; cada objeto lleva id_material, tipo_movimiento,
-- cantidad y, opcionalmente, numero_denuncia, id_detalle_origen,
-- observaciones y codigo_carnet.
create procedure sp_registrar_visita(
    in  p_id_usuario       int unsigned,
    in  p_id_persona       int unsigned,
    in  p_empleado_id      varchar(20),
    in  p_renglon          char(3),
    in  p_nombre_1         varchar(60),
    in  p_nombre_2         varchar(60),
    in  p_apellido_1       varchar(60),
    in  p_apellido_2       varchar(60),
    in  p_ubicacion_fisica varchar(255),
    in  p_telefono         varchar(20),
    in  p_lineas           json,
    out p_id_visita        int unsigned
)
main: begin
    declare v_activo_usuario boolean;
    declare v_persona_usuario int unsigned;
    declare v_activo_persona boolean;
    declare v_materiales int unsigned;
    declare v_invalidas int unsigned;
    declare v_fin boolean default false;
    declare v_orden int unsigned;
    declare v_id_material varchar(30);
    declare v_tipo varchar(20);
    declare v_cantidad int unsigned;
    declare v_denuncia varchar(50);
    declare v_origen int unsigned;
    declare v_observaciones varchar(255);
    declare v_codigo_carnet varchar(60);
    declare v_id_persona_impresion int unsigned;
    declare v_stock int unsigned;
    declare v_delta int;
    declare v_id_detalle int unsigned;

    declare c_lineas cursor for
        select t.orden, t.id_material, t.tipo_movimiento, t.cantidad,
               t.numero_denuncia, t.id_detalle_origen, t.observaciones, t.codigo_carnet, t.id_persona_impresion
          from tmp_lineas_visita t
          join materiales m on m.id_material = t.id_material
         order by t.id_material, t.orden
         for update;
    declare continue handler for not found set v_fin = true;
    declare exit handler for sqlexception
    begin
        rollback;
        drop temporary table if exists tmp_lineas_visita;
        resignal;
    end;

    set p_id_visita = null;

    if p_lineas is null or json_type(p_lineas) <> 'ARRAY' or json_length(p_lineas) = 0 then
        signal sqlstate '45000' set message_text = 'La visita debe incluir al menos una linea';
    end if;
    if p_renglon is null or p_renglon not regexp '^[0-9]{3}$' then
        signal sqlstate '45000' set message_text = 'El renglon debe tener tres digitos, por ejemplo 011';
    end if;
    if coalesce(char_length(trim(p_empleado_id)), 0) = 0
       or coalesce(char_length(trim(p_nombre_1)), 0) = 0
       or coalesce(char_length(trim(p_apellido_1)), 0) = 0
       or coalesce(char_length(trim(p_ubicacion_fisica)), 0) = 0 then
        signal sqlstate '45000' set message_text = 'Faltan datos obligatorios del empleado o de su ubicacion';
    end if;

    start transaction;

    select max(activo), max(id_persona)
      into v_activo_usuario, v_persona_usuario
      from usuarios
     where id_usuario = p_id_usuario;
    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario que registra la visita no existe o esta inactivo';
    end if;

    select max(activo) into v_activo_persona
      from personal_atencion
     where id_persona = p_id_persona;
    if v_activo_persona is null or v_activo_persona <> true then
        signal sqlstate '45000' set message_text = 'La persona que atiende no existe o esta inactiva';
    end if;
    if v_persona_usuario is not null and v_persona_usuario <> p_id_persona then
        signal sqlstate '45000' set message_text = 'El usuario esta ligado a otra persona de atencion';
    end if;

    create temporary table tmp_lineas_visita (
        orden              int unsigned not null,
        id_material        varchar(30)  null,
        tipo_movimiento    varchar(20)  null,
        cantidad           int unsigned null,
        numero_denuncia    varchar(50)  null,
        id_detalle_origen  int unsigned null,
        observaciones      varchar(255) null,
        codigo_carnet      varchar(60)  null,
        id_persona_impresion int unsigned null,
        primary key (orden)
    ) engine = memory;

    insert into tmp_lineas_visita
        (orden, id_material, tipo_movimiento, cantidad, numero_denuncia, id_detalle_origen, observaciones, codigo_carnet, id_persona_impresion)
    select jt.orden, jt.id_material, jt.tipo_movimiento, jt.cantidad,
           jt.numero_denuncia, jt.id_detalle_origen, jt.observaciones, jt.codigo_carnet, jt.id_persona_impresion
      from json_table(p_lineas, '$[*]' columns (
               orden             for ordinality,
               id_material       varchar(30)  path '$.id_material'       error on empty error on error,
               tipo_movimiento   varchar(20)  path '$.tipo_movimiento'   error on empty error on error,
               cantidad          int unsigned path '$.cantidad'          error on empty error on error,
               numero_denuncia   varchar(50)  path '$.numero_denuncia'   null on empty null on error,
               id_detalle_origen int unsigned path '$.id_detalle_origen' null on empty null on error,
               observaciones     varchar(255) path '$.observaciones'     null on empty null on error,
               codigo_carnet     varchar(60)  path '$.codigo_carnet'     null on empty null on error,
               id_persona_impresion int unsigned path '$.id_persona_impresion' null on empty null on error
           )) as jt;

    select count(*) into v_invalidas
      from tmp_lineas_visita
     where coalesce(char_length(trim(id_material)), 0) = 0
        or tipo_movimiento not in ('ENTREGA', 'EXTRAVIO', 'DEVOLUCION_EMPLEADO')
        or cantidad is null or cantidad = 0
        or (tipo_movimiento = 'EXTRAVIO' and coalesce(char_length(trim(numero_denuncia)), 0) = 0)
        or (tipo_movimiento <> 'EXTRAVIO' and numero_denuncia is not null)
        or (tipo_movimiento <> 'DEVOLUCION_EMPLEADO' and id_detalle_origen is not null);
    if v_invalidas > 0 then
        signal sqlstate '45000' set message_text = 'Hay una linea de visita con datos invalidos';
    end if;

    select count(*) into v_materiales
      from materiales m
      join (select distinct id_material from tmp_lineas_visita) t on t.id_material = m.id_material;
    if v_materiales <> (select count(distinct id_material) from tmp_lineas_visita) then
        signal sqlstate '45000' set message_text = 'Uno o mas materiales de la visita no existen';
    end if;

    select count(*) into v_invalidas
      from tmp_lineas_visita t
      join materiales m on m.id_material = t.id_material
     where m.activo <> true;
    if v_invalidas > 0 then
        signal sqlstate '45000' set message_text = 'No se puede registrar una visita con un material inactivo';
    end if;

    select count(*) into v_invalidas
      from tmp_lineas_visita t
      join materiales m on m.id_material = t.id_material
     where (t.codigo_carnet is not null
              and (m.es_carnet <> true or t.tipo_movimiento <> 'ENTREGA' or t.cantidad <> 1))
        or (m.es_carnet = true and t.tipo_movimiento = 'ENTREGA'
              and (coalesce(char_length(trim(t.codigo_carnet)), 0) = 0 or t.id_persona_impresion is null))
        or (t.id_persona_impresion is not null
              and (m.es_carnet <> true or t.tipo_movimiento <> 'ENTREGA' or t.cantidad <> 1));
    if v_invalidas > 0 then
        signal sqlstate '45000' set message_text = 'Cada entrega de carnet debe ser una unidad e incluir codigo y persona que imprimio';
    end if;
    select count(*) into v_invalidas
      from tmp_lineas_visita t
      join materiales m on m.id_material = t.id_material
      left join personal_atencion pi on pi.id_persona = t.id_persona_impresion
     where m.es_carnet = true and t.tipo_movimiento = 'ENTREGA'
       and (pi.id_persona is null or pi.activo <> true);
    if v_invalidas > 0 then
        signal sqlstate '45000' set message_text = 'La persona que imprimio el carnet no existe o esta inactiva';
    end if;

    insert into visitas
        (id_usuario, id_persona, empleado_id, renglon, nombre_1, nombre_2,
         apellido_1, apellido_2, ubicacion_fisica, telefono)
    values
        (p_id_usuario, p_id_persona, trim(p_empleado_id), p_renglon,
         trim(p_nombre_1), nullif(trim(p_nombre_2), ''), trim(p_apellido_1), nullif(trim(p_apellido_2), ''),
         trim(p_ubicacion_fisica), nullif(trim(p_telefono), ''));
    set p_id_visita = last_insert_id();

    open c_lineas;
    bucle_lineas: loop
        fetch c_lineas into v_orden, v_id_material, v_tipo, v_cantidad,
                           v_denuncia, v_origen, v_observaciones, v_codigo_carnet, v_id_persona_impresion;
        if v_fin then
            leave bucle_lineas;
        end if;

        select cantidad_material into v_stock
          from materiales
         where id_material = v_id_material;
        set v_delta = if(v_tipo in ('ENTREGA', 'EXTRAVIO'), -v_cantidad, v_cantidad);
        if cast(v_stock as signed) + v_delta < 0 then
            signal sqlstate '45000' set message_text = 'No hay existencias suficientes para registrar una linea de visita';
        end if;

        insert into detalle_visita
            (id_visita, id_material, tipo_movimiento, cantidad, numero_denuncia, id_detalle_origen, observaciones)
        values
            (p_id_visita, v_id_material, v_tipo, v_cantidad, v_denuncia, v_origen, nullif(trim(v_observaciones), ''));
        set v_id_detalle = last_insert_id();

        if v_codigo_carnet is not null then
            insert into carnet_emitido
                (id_detalle_entrega, codigo_carnet, id_usuario, id_persona, id_persona_impresion)
            values (v_id_detalle, trim(v_codigo_carnet), p_id_usuario, p_id_persona, v_id_persona_impresion);
        end if;

        insert into kardex
            (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior,
             id_detalle_visita, id_usuario, id_persona)
        values
            (v_id_material, v_tipo, v_delta, v_stock, cast(v_stock as signed) + v_delta,
             v_id_detalle, p_id_usuario, p_id_persona);
        update materiales
           set cantidad_material = cast(v_stock as signed) + v_delta
         where id_material = v_id_material;
    end loop;
    close c_lineas;
    drop temporary table tmp_lineas_visita;
    commit;
end$$

-- Registra una merma y su salida de stock como una sola transaccion.
create procedure sp_registrar_merma(
    in  p_id_usuario    int unsigned,
    in  p_id_persona    int unsigned,
    in  p_id_material   varchar(30),
    in  p_cantidad      int unsigned,
    in  p_codigo_carnet varchar(60),
    in  p_motivo        varchar(255),
    out p_id_merma      int unsigned
)
main: begin
    declare v_activo_usuario boolean;
    declare v_persona_usuario int unsigned;
    declare v_activo_persona boolean;
    declare v_stock int unsigned;
    declare v_es_carnet boolean;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    set p_id_merma = null;
    if p_cantidad is null or p_cantidad = 0 or coalesce(char_length(trim(p_id_material)), 0) = 0
       or coalesce(char_length(trim(p_motivo)), 0) = 0 then
        signal sqlstate '45000' set message_text = 'La merma requiere material, cantidad mayor que cero y motivo';
    end if;

    start transaction;
    select max(activo), max(id_persona)
      into v_activo_usuario, v_persona_usuario
      from usuarios where id_usuario = p_id_usuario;
    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario que registra la merma no existe o esta inactivo';
    end if;
    select max(activo) into v_activo_persona
      from personal_atencion where id_persona = p_id_persona;
    if v_activo_persona is null or v_activo_persona <> true then
        signal sqlstate '45000' set message_text = 'La persona que registra la merma no existe o esta inactiva';
    end if;
    if v_persona_usuario is not null and v_persona_usuario <> p_id_persona then
        signal sqlstate '45000' set message_text = 'El usuario esta ligado a otra persona de atencion';
    end if;

    select cantidad_material, es_carnet into v_stock, v_es_carnet
      from materiales
     where id_material = p_id_material
     for update;
    if v_stock is null then
        signal sqlstate '45000' set message_text = 'El material de la merma no existe';
    end if;
    if (select activo from materiales where id_material = p_id_material) <> true then
        signal sqlstate '45000' set message_text = 'No se puede registrar una merma con un material inactivo';
    end if;
    if v_stock < p_cantidad then
        signal sqlstate '45000' set message_text = 'No hay existencias suficientes para registrar la merma';
    end if;
    if p_codigo_carnet is not null and (v_es_carnet <> true or p_cantidad <> 1) then
        signal sqlstate '45000' set message_text = 'Un codigo de carnet requiere una merma unitaria de un material marcado como carnet';
    end if;

    insert into mermas (id_material, cantidad, codigo_carnet, motivo, id_usuario, id_persona)
    values (p_id_material, p_cantidad, nullif(trim(p_codigo_carnet), ''), trim(p_motivo), p_id_usuario, p_id_persona);
    set p_id_merma = last_insert_id();

    insert into kardex
        (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior,
         id_merma, id_usuario, id_persona)
    values
        (p_id_material, 'MERMA', -p_cantidad, v_stock, v_stock - p_cantidad,
         p_id_merma, p_id_usuario, p_id_persona);
    update materiales set cantidad_material = v_stock - p_cantidad where id_material = p_id_material;
    commit;
end$$

-- Guarda un comprobante ya comprimido y validado por los CHECK de la base.
create procedure sp_adjuntar_comprobante(
    in  p_id_visita       int unsigned,
    in  p_nombre_archivo  varchar(120),
    in  p_tipo_mime       varchar(20),
    in  p_tamano_bytes    int unsigned,
    in  p_hash_sha256     char(64),
    in  p_imagen          mediumblob,
    in  p_id_usuario      int unsigned,
    in  p_id_persona      int unsigned,
    out p_id_documento    int unsigned
)
main: begin
    declare v_activo_usuario boolean;
    declare v_persona_usuario int unsigned;
    declare v_activo_persona boolean;
    declare v_visita int unsigned;

    declare exit handler for sqlexception
    begin
        rollback;
        resignal;
    end;

    set p_id_documento = null;
    start transaction;
    select max(activo), max(id_persona)
      into v_activo_usuario, v_persona_usuario
      from usuarios where id_usuario = p_id_usuario;
    if v_activo_usuario is null or v_activo_usuario <> true then
        signal sqlstate '45000' set message_text = 'El usuario que adjunta el comprobante no existe o esta inactivo';
    end if;
    select max(activo) into v_activo_persona
      from personal_atencion where id_persona = p_id_persona;
    if v_activo_persona is null or v_activo_persona <> true then
        signal sqlstate '45000' set message_text = 'La persona que adjunta el comprobante no existe o esta inactiva';
    end if;
    if v_persona_usuario is not null and v_persona_usuario <> p_id_persona then
        signal sqlstate '45000' set message_text = 'El usuario esta ligado a otra persona de atencion';
    end if;
    select max(id_visita) into v_visita from visitas where id_visita = p_id_visita;
    if v_visita is null then
        signal sqlstate '45000' set message_text = 'La visita del comprobante no existe';
    end if;

    insert into visita_documento
        (id_visita, nombre_archivo, tipo_mime, tamano_bytes, hash_sha256, imagen, id_usuario, id_persona)
    values
        (p_id_visita, trim(p_nombre_archivo), p_tipo_mime, p_tamano_bytes, lower(p_hash_sha256), p_imagen,
         p_id_usuario, p_id_persona);
    set p_id_documento = last_insert_id();
    commit;
end$$

-- Busca visitas registradas en un dia, semana o mes. El texto puede ser ID,
-- nombre o apellido; las fechas siempre delimitan el periodo consultado.
create procedure sp_buscar_visitas(
    in p_fecha_inicio date,
    in p_fecha_fin    date,
    in p_busqueda     varchar(100)
)
main: begin
    if p_fecha_inicio is null or p_fecha_fin is null or p_fecha_fin < p_fecha_inicio then
        signal sqlstate '45000' set message_text = 'El periodo de busqueda no es valido';
    end if;

    select v.id_visita, v.fecha_visita, v.empleado_id, v.renglon,
           v.nombre_1, v.nombre_2, v.apellido_1, v.apellido_2, v.ubicacion_fisica, v.telefono,
           pa.nombre_completo as atendio,
           exists (select 1 from visita_documento d where d.id_visita = v.id_visita) as tiene_comprobante,
           group_concat(ce.codigo_carnet order by ce.codigo_carnet separator ', ') as codigos_carnet
      from visitas v
      join personal_atencion pa on pa.id_persona = v.id_persona
      left join detalle_visita dv on dv.id_visita = v.id_visita
      left join carnet_emitido ce on ce.id_detalle_entrega = dv.id_detalle
     where v.fecha_visita >= p_fecha_inicio
       and v.fecha_visita < date_add(p_fecha_fin, interval 1 day)
       and (coalesce(char_length(trim(p_busqueda)), 0) = 0
            or v.empleado_id like concat('%', trim(p_busqueda), '%')
            or concat_ws(' ', v.nombre_1, v.nombre_2, v.apellido_1, v.apellido_2) like concat('%', trim(p_busqueda), '%'))
     group by v.id_visita, v.fecha_visita, v.empleado_id, v.renglon,
              v.nombre_1, v.nombre_2, v.apellido_1, v.apellido_2, v.ubicacion_fisica, v.telefono, pa.nombre_completo
     order by v.fecha_visita desc, v.id_visita desc;
end$$

delimiter ;

-- Verificacion: cuatro procedimientos de operacion.
select routine_name
  from information_schema.routines
 where routine_schema = database()
   and routine_type = 'PROCEDURE'
 order by routine_name;
