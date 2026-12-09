-- ============================================================
-- pruebas_material_inicial_v4_7.sql
-- P01 crea MAT-V47 con cinco unidades y una fila AJUSTE.
-- P02 produce ERROR 1644 por motivo vacio y revierte completo.
-- ============================================================
use inventario_rrhh_prueba;

select u.id_usuario, u.id_persona
  into @u_material, @p_material
  from usuarios u
 where u.rol = 'DESARROLLADOR'
   and u.activo = true
   and u.id_persona is not null
 order by u.id_usuario
 limit 1;

-- P01 ESPERADO: material con stock 5 y un AJUSTE de carga inicial.
call sp_crear_material_inicial(
    @u_material, @p_material, 'MAT-V47', 'Material prueba alta inicial v47',
    5, false, null, 'Carga inicial prueba v4.7'
);

select m.id_material, m.cantidad_material,
       coalesce(sum(k.cantidad_movimiento), 0) as kardex_acumulado
  from materiales m
  left join kardex k on k.id_material = m.id_material
 where m.id_material = 'MAT-V47'
 group by m.id_material, m.cantidad_material;

-- P02 ESPERADO: ERROR 1644 y no existe MAT-V47-ERROR.
call sp_crear_material_inicial(
    @u_material, @p_material, 'MAT-V47-ERROR', 'Material invalido v47',
    1, false, null, ''
);
select count(*) as materiales_invalidos
  from materiales
 where id_material = 'MAT-V47-ERROR';

-- P03 ESPERADO: el informe mensual devuelve MAT-V47 con 0, 5, 0, 5.
call sp_listar_inventario_mensual(curdate());
select * from v_control_stock where diferencia <> 0;
