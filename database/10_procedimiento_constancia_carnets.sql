-- ============================================================
-- 10_procedimiento_constancia_carnets.sql  (v4.5)
-- Requiere v4.4. Devuelve las filas de la constancia mensual de
-- carnets para un solo renglon; no crea movimientos ni archivos.
-- ============================================================

drop procedure if exists sp_listar_constancia_carnets;

delimiter $$

create procedure sp_listar_constancia_carnets(
    in p_mes     date,
    in p_renglon char(3)
)
main: begin
    declare v_inicio date;
    declare v_fin date;

    if p_mes is null then
        signal sqlstate '45000' set message_text = 'La constancia requiere un mes valido';
    end if;
    if p_renglon is null or p_renglon not regexp '^[0-9]{3}$' then
        signal sqlstate '45000' set message_text = 'El renglon debe tener tres digitos, por ejemplo 011';
    end if;

    set v_inicio = date_add(last_day(date_sub(p_mes, interval 1 month)), interval 1 day);
    set v_fin = date_add(v_inicio, interval 1 month);

    select row_number() over (order by ce.fecha_emision, ce.id_carnet) as numero,
           v.empleado_id as id,
           v.apellido_1,
           v.apellido_2,
           concat_ws(' ', v.nombre_1, v.nombre_2) as nombres,
           ce.codigo_carnet as tarjeta
      from carnet_emitido ce
      join detalle_visita dv on dv.id_detalle = ce.id_detalle_entrega
      join visitas v on v.id_visita = dv.id_visita
     where ce.fecha_emision >= v_inicio
       and ce.fecha_emision < v_fin
       and v.renglon = p_renglon
     order by ce.fecha_emision, ce.id_carnet;
end$$

delimiter ;
