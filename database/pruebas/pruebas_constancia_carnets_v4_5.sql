-- ============================================================
-- pruebas_constancia_carnets_v4_5.sql
-- Requiere v4.4, 08, 09, 10 y las pruebas anteriores.
-- C02 produce ERROR 1644 esperado por renglon invalido.
-- ============================================================
use inventario_rrhh_prueba;

-- C01 ESPERADO: una fila con CARNET-V42-001 y datos del renglon 011.
call sp_listar_constancia_carnets(curdate(), '011');

-- C01b ESPERADO: 1. La constancia incluye solo un carnet emitido del renglon 011.
set @inicio_constancia = date_add(last_day(date_sub(curdate(), interval 1 month)), interval 1 day);
select count(*) as constancias_renglon_011
  from carnet_emitido ce
  join detalle_visita dv on dv.id_detalle = ce.id_detalle_entrega
  join visitas v on v.id_visita = dv.id_visita
 where ce.fecha_emision >= @inicio_constancia
   and ce.fecha_emision < date_add(@inicio_constancia, interval 1 month)
   and v.renglon = '011';

-- C02 ESPERADO: ERROR 1644. No se permite un renglon incompleto.
call sp_listar_constancia_carnets(curdate(), '11');
