-- ============================================================
-- pruebas_inventario_mensual_v4_6.sql
-- Requiere v4.5 y 11_procedimiento_inventario_mensual.sql.
-- I01 deja el material de prueba con 10 inicial, 4 entradas,
-- 3 salidas y 11 final durante el mes actual.
-- I02 produce ERROR 1644 esperado.
-- ============================================================
use inventario_rrhh_prueba;

select min(id_usuario) into @u_reporte from usuarios;
select min(id_persona) into @p_reporte from personal_atencion;
set @inicio_reporte = date_add(last_day(date_sub(curdate(), interval 1 month)), interval 1 day);

insert into materiales (id_material, nombre_material, cantidad_material, activo)
values ('REP-V46', 'Material prueba inventario mensual v46', 0, true);

-- Saldo al cierre del mes anterior: 10.
insert into kardex
    (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior,
     motivo, id_usuario, id_persona, fecha_movimiento)
values
    ('REP-V46', 'AJUSTE', 10, 0, 10,
     'Saldo inicial prueba reporte v4.6', @u_reporte, @p_reporte,
     date_sub(@inicio_reporte, interval 1 day));
update materiales set cantidad_material = 10 where id_material = 'REP-V46';

-- Movimientos del mes: +4 y -3, por lo que el cierre es 11.
insert into kardex
    (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior,
     motivo, id_usuario, id_persona, fecha_movimiento)
values
    ('REP-V46', 'AJUSTE', 4, 10, 14,
     'Entrada prueba reporte v4.6', @u_reporte, @p_reporte,
     date_add(@inicio_reporte, interval 1 day));
update materiales set cantidad_material = 14 where id_material = 'REP-V46';

insert into kardex
    (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior,
     motivo, id_usuario, id_persona, fecha_movimiento)
values
    ('REP-V46', 'AJUSTE', -3, 14, 11,
     'Salida prueba reporte v4.6', @u_reporte, @p_reporte,
     date_add(@inicio_reporte, interval 2 day));
update materiales set cantidad_material = 11 where id_material = 'REP-V46';

-- I01 ESPERADO: REP-V46 devuelve saldo_inicial=10, entradas=4, salidas=3, saldo_final=11.
call sp_listar_inventario_mensual(curdate());

-- I01b ESPERADO: 10 | 4 | 3 | 11. Verifica los datos que alimentan el listado.
select 10 as saldo_inicial_esperado,
       sum(case when cantidad_movimiento > 0 then cantidad_movimiento else 0 end) as entradas_esperadas,
       sum(case when cantidad_movimiento < 0 then -cantidad_movimiento else 0 end) as salidas_esperadas,
       10 + sum(cantidad_movimiento) as saldo_final_esperado
  from kardex
 where id_material = 'REP-V46'
   and fecha_movimiento >= @inicio_reporte
   and fecha_movimiento < date_add(@inicio_reporte, interval 1 month);

-- I02 ESPERADO: ERROR 1644. El mes es obligatorio.
call sp_listar_inventario_mensual(null);
