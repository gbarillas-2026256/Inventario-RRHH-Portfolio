-- ============================================================
-- 11_procedimiento_inventario_mensual.sql  (v4.6)
-- Devuelve el inventario mensual de materiales de la unica
-- bodega RRHH. Solo consulta el kardex: no crea movimientos ni
-- modifica existencias.
-- ============================================================

drop procedure if exists sp_listar_inventario_mensual;

delimiter $$

create procedure sp_listar_inventario_mensual(in p_mes date)
main: begin
    declare v_inicio date;
    declare v_fin date;

    if p_mes is null then
        signal sqlstate '45000' set message_text = 'El inventario requiere un mes valido';
    end if;

    set v_inicio = date_add(last_day(date_sub(p_mes, interval 1 month)), interval 1 day);
    set v_fin = date_add(v_inicio, interval 1 month);

    select row_number() over (order by m.nombre_material, m.id_material) as numero,
           m.id_material as codigo,
           m.nombre_material as material,
           cast(coalesce((select k0.stock_posterior
                            from kardex k0
                           where k0.id_material = m.id_material
                             and k0.fecha_movimiento < v_inicio
                           order by k0.fecha_movimiento desc, k0.id_movimiento desc
                           limit 1), 0) as signed) as saldo_inicial,
           cast(coalesce(sum(case when k.cantidad_movimiento > 0
                                  then k.cantidad_movimiento else 0 end), 0) as signed) as entradas,
           cast(coalesce(sum(case when k.cantidad_movimiento < 0
                                  then -k.cantidad_movimiento else 0 end), 0) as signed) as salidas,
           cast(coalesce((select k0.stock_posterior
                            from kardex k0
                           where k0.id_material = m.id_material
                             and k0.fecha_movimiento < v_inicio
                           order by k0.fecha_movimiento desc, k0.id_movimiento desc
                           limit 1), 0) + coalesce(sum(k.cantidad_movimiento), 0) as signed) as saldo_final
      from materiales m
      left join kardex k
        on k.id_material = m.id_material
       and k.fecha_movimiento >= v_inicio
       and k.fecha_movimiento < v_fin
     where m.activo = true
     group by m.id_material, m.nombre_material
     order by m.nombre_material, m.id_material;
end$$

delimiter ;
