-- ============================================================
-- pruebas_eliminar_historial_material_v5_9.sql
-- Pruebas del flujo en dos pasos:
--   1. sp_eliminar_material crea notificaciones con desglose y
--      conserva material e historial.
--   2. sp_eliminar_historial_material borra el historial y el
--      material, y marca las notificaciones como historial_borrado.
--
-- SOLO para inventario_rrhh_prueba. Se ejecuta con mysql --force:
-- los casos "ESPERADO: ERROR" fallan a proposito.
-- Requiere la regresion previa (v5.8 aplicado).
-- ============================================================

use inventario_rrhh_prueba;

select u.id_usuario, u.id_persona
  into @u_admin_v59, @p_admin_v59
  from usuarios u
 where u.rol = 'DESARROLLADOR'
   and u.activo = true
   and u.id_persona is not null
 order by u.id_usuario
 limit 1;

select u.id_usuario, u.id_persona
  into @u_op_v59, @p_op_v59
  from usuarios u
 where u.rol = 'OPERADOR'
   and u.activo = true
   and u.id_persona is not null
 order by u.id_usuario
 limit 1;

-- Limpieza de una corrida anterior (la regresion recrea la base, pero
-- esto permite repetir el archivo sobre la misma base de prueba).
delete from notificaciones_sistema
 where id_material_eliminado in ('MAT-V59-DEL', 'MAT-V59-SIN', 'MAT-V59-CAR');

-- ============================================================
-- V59-00: material con stock, kardex, visita, compra, ingreso,
-- merma y devolucion a proveedor.
-- ============================================================
call sp_crear_material_inicial(
    @u_admin_v59, @p_admin_v59,
    'MAT-V59-DEL', 'Material prueba historial v5.9',
    10, false, null, 'Carga inicial prueba v5.9'
);

call sp_registrar_merma(
    @u_admin_v59, @p_admin_v59,
    'MAT-V59-DEL', 1, null, 'Merma prueba v5.9', @merma_v59
);

set @lineas_visita_v59 := json_array(
    json_object('id_material', 'MAT-V59-DEL', 'tipo_movimiento', 'ENTREGA', 'cantidad', 1)
);
call sp_registrar_visita(
    @u_admin_v59, @p_admin_v59,
    'V59-EMP', '011', 'Empleado', 'Prueba', 'V59', null,
    'RRHH', null, @lineas_visita_v59, @visita_v59
);

call sp_crear_proveedor(
    @u_admin_v59, @p_admin_v59,
    'Proveedor V59', 'Contacto V59', '5555-5959',
    'v59@example.com', 'Direccion V59', @prov_v59
);

set @lineas_sol_v59 := json_array(
    json_object('id_material', 'MAT-V59-DEL', 'cantidad', 5, 'marca', 'V59')
);
call sp_crear_solicitud_compra(
    @u_admin_v59, @p_admin_v59, @prov_v59, null,
    'Solicitud V59', true, @lineas_sol_v59, @sol_v59
);

select id_detalle_solicitud
  into @ds_v59
  from detalle_solicitud_compra
 where id_solicitud_compra = @sol_v59
   and id_material = 'MAT-V59-DEL';

call sp_registrar_ingreso(
    @u_admin_v59, @p_admin_v59, @sol_v59, 'Ingreso V59',
    json_array(json_object(
        'id_detalle_solicitud', @ds_v59,
        'id_material', 'MAT-V59-DEL',
        'cantidad', 3,
        'estado_material', 'BUEN_ESTADO',
        'material_adicional', 0
    )), @ing_v59
);

select id_detalle_ingreso
  into @di_v59
  from detalle_ingreso
 where id_ingreso = @ing_v59
   and id_detalle_solicitud = @ds_v59;

call sp_registrar_devolucion_proveedor(
    @u_admin_v59, @p_admin_v59, @di_v59, 1, 'Devolucion V59', @dev_v59
);

select 'V59-00 material con historial completo' as prueba,
       if((select count(*) from materiales where id_material = 'MAT-V59-DEL') = 1
          and (select count(*) from kardex where id_material = 'MAT-V59-DEL') = 5
          and (select count(*) from detalle_visita where id_material = 'MAT-V59-DEL') = 1
          and (select count(*) from detalle_solicitud_compra where id_material = 'MAT-V59-DEL') = 1
          and (select count(*) from detalle_ingreso where id_material = 'MAT-V59-DEL') = 1
          and (select count(*) from mermas where id_material = 'MAT-V59-DEL') = 1
          and (select count(*) from devoluciones_proveedor where id_detalle_ingreso = @di_v59) = 1
          and (select cantidad_material from materiales where id_material = 'MAT-V59-DEL') = 10,
          'OK', 'FALLO') as resultado;

-- ============================================================
-- V59-01: la solicitud NO borra el material ni el historial.
-- ============================================================
call sp_eliminar_material(@u_admin_v59, @p_admin_v59, 'MAT-V59-DEL');

select 'V59-01 solicitud conserva material e historial' as prueba,
       if((select count(*) from materiales where id_material = 'MAT-V59-DEL') = 1
          and (select count(*) from kardex where id_material = 'MAT-V59-DEL') = 5
          and (select count(*) from detalle_visita where id_material = 'MAT-V59-DEL') = 1
          and (select count(*) from notificaciones_sistema
                where id_material_eliminado = 'MAT-V59-DEL'
                  and tipo = 'ELIMINACION_MATERIAL'
                  and historial_borrado = false
                  and eliminado = false) = 2,
          'OK', 'FALLO') as resultado;

-- ============================================================
-- V59-02: el desglose incluye todos los origenes del historial.
-- ============================================================
select 'V59-02 desglose completo en notificacion' as prueba,
       if((select count(*) from notificaciones_sistema
            where id_material_eliminado = 'MAT-V59-DEL'
              and tipo = 'ELIMINACION_MATERIAL'
              and desglose_movimientos like '%Kardex: 5 %'
              and desglose_movimientos like '%Visitas: 1 %'
              and desglose_movimientos like '%Solicitudes de compra: 1 %'
              and desglose_movimientos like '%Ingresos: 1 %'
              and desglose_movimientos like '%Mermas: 1 %'
              and desglose_movimientos like '%Devoluciones a proveedor: 1 %'
              and desglose_movimientos like '%Carnets emitidos: 0%'
              and desglose_movimientos like '%Total de registros de historial: 10%') = 2,
          'OK', 'FALLO') as resultado;

-- ============================================================
-- V59-03 ESPERADO: ERROR. Solicitud duplicada rechazada.
-- ============================================================
call sp_eliminar_material(@u_admin_v59, @p_admin_v59, 'MAT-V59-DEL');

select 'V59-03 solicitud duplicada rechazada' as prueba,
       if((select count(*) from notificaciones_sistema
            where id_material_eliminado = 'MAT-V59-DEL') = 2,
          'OK', 'FALLO') as resultado;

-- ============================================================
-- V59-04 ESPERADO: ERROR. OPERADOR no puede listar notificaciones.
-- ============================================================
call sp_listar_notificaciones(@u_op_v59);

select 'V59-04 operador no lista notificaciones' as prueba,
       if(@u_op_v59 is not null
          and (select count(*) from notificaciones_sistema
                where id_material_eliminado = 'MAT-V59-DEL') = 2,
          'OK', 'FALLO') as resultado;

-- ============================================================
-- V59-05 ESPERADO: ERROR. OPERADOR no puede eliminar historial.
-- ============================================================
call sp_eliminar_historial_material(@u_op_v59, @p_op_v59, 'MAT-V59-DEL');

select 'V59-05 operador no elimina historial' as prueba,
       if(@u_op_v59 is not null
          and (select count(*) from materiales where id_material = 'MAT-V59-DEL') = 1
          and (select count(*) from kardex where id_material = 'MAT-V59-DEL') = 5,
          'OK', 'FALLO') as resultado;

-- ============================================================
-- V59-06: el DESARROLLADOR confirma y se borra todo el historial.
-- ============================================================
call sp_eliminar_historial_material(@u_admin_v59, @p_admin_v59, 'MAT-V59-DEL');

select 'V59-06 historial y material eliminados' as prueba,
       if((select count(*) from materiales where id_material = 'MAT-V59-DEL') = 0
          and (select count(*) from kardex where id_material = 'MAT-V59-DEL') = 0
          and (select count(*) from detalle_visita where id_material = 'MAT-V59-DEL') = 0
          and (select count(*) from detalle_solicitud_compra where id_material = 'MAT-V59-DEL') = 0
          and (select count(*) from detalle_ingreso where id_material = 'MAT-V59-DEL') = 0
          and (select count(*) from mermas where id_material = 'MAT-V59-DEL') = 0
          and (select count(*) from devoluciones_proveedor where id_detalle_ingreso = @di_v59) = 0,
          'OK', 'FALLO') as resultado;

-- ============================================================
-- V59-07: las dos notificaciones quedan como historial eliminado.
-- ============================================================
select 'V59-07 notificaciones marcadas historial eliminado' as prueba,
       if((select count(*) from notificaciones_sistema
            where id_material_eliminado = 'MAT-V59-DEL'
              and historial_borrado = true
              and fecha_historial_borrado is not null
              and desglose_movimientos is not null) = 2,
          'OK', 'FALLO') as resultado;

-- ============================================================
-- V59-08: la notificacion revisada se puede marcar leida y ocultar.
-- ============================================================
select id_notificacion
  into @n_dev_v59
  from notificaciones_sistema
 where id_material_eliminado = 'MAT-V59-DEL'
   and destinatario_rol = 'DESARROLLADOR'
 limit 1;

call sp_marcar_notificacion_leida(@u_admin_v59, @n_dev_v59);
call sp_eliminar_notificacion(@u_admin_v59, @n_dev_v59);

select 'V59-08 notificacion leida y ocultada' as prueba,
       if((select count(*) from notificaciones_sistema
            where id_notificacion = @n_dev_v59
              and leido = true
              and fecha_lectura is not null
              and eliminado = true) = 1,
          'OK', 'FALLO') as resultado;

-- ============================================================
-- V59-09: segunda confirmacion idempotente (material ya borrado).
-- ============================================================
call sp_eliminar_historial_material(@u_admin_v59, @p_admin_v59, 'MAT-V59-DEL');

select 'V59-09 segunda confirmacion idempotente' as prueba,
       if((select count(*) from notificaciones_sistema
            where id_material_eliminado = 'MAT-V59-DEL'
              and historial_borrado = true) = 2,
          'OK', 'FALLO') as resultado;

-- ============================================================
-- V59-10 y V59-11: material sin historial tambien pasa por los dos pasos.
-- ============================================================
call sp_crear_material_inicial(
    @u_admin_v59, @p_admin_v59,
    'MAT-V59-SIN', 'Material sin historial v5.9',
    0, false, null, 'Alta sin stock v5.9'
);

call sp_eliminar_material(@u_admin_v59, @p_admin_v59, 'MAT-V59-SIN');

select 'V59-10 material sin historial conserva hasta confirmar' as prueba,
       if((select count(*) from materiales where id_material = 'MAT-V59-SIN') = 1
          and (select count(*) from notificaciones_sistema
                where id_material_eliminado = 'MAT-V59-SIN'
                  and historial_borrado = false) = 2,
          'OK', 'FALLO') as resultado;

call sp_eliminar_historial_material(@u_admin_v59, @p_admin_v59, 'MAT-V59-SIN');

select 'V59-11 material sin historial eliminado' as prueba,
       if((select count(*) from materiales where id_material = 'MAT-V59-SIN') = 0
          and (select count(*) from notificaciones_sistema
                where id_material_eliminado = 'MAT-V59-SIN'
                  and historial_borrado = true) = 2,
          'OK', 'FALLO') as resultado;

-- ============================================================
-- V59-12 a V59-14: carnet emitido (tabla inmutable con excepcion
-- controlada) tambien se borra con la confirmacion definitiva.
-- ============================================================
call sp_crear_material_inicial(
    @u_admin_v59, @p_admin_v59,
    'MAT-V59-CAR', 'Carnet prueba v5.9',
    2, true, null, 'Carga inicial carnet v5.9'
);

set @lineas_carnet_v59 := json_array(json_object(
    'id_material', 'MAT-V59-CAR',
    'tipo_movimiento', 'ENTREGA',
    'cantidad', 1,
    'codigo_carnet', 'CAR-V59-001',
    'id_persona_impresion', @p_admin_v59
));
call sp_registrar_visita(
    @u_admin_v59, @p_admin_v59,
    'V59-CAR', '011', 'Carnet', 'Prueba', 'V59', null,
    'RRHH', null, @lineas_carnet_v59, @visita_car_v59
);

select 'V59-12 carnet emitido registrado' as prueba,
       if((select count(*) from carnet_emitido where codigo_carnet = 'CAR-V59-001') = 1,
          'OK', 'FALLO') as resultado;

call sp_eliminar_material(@u_admin_v59, @p_admin_v59, 'MAT-V59-CAR');

select 'V59-13 desglose incluye carnet emitido' as prueba,
       if((select count(*) from notificaciones_sistema
            where id_material_eliminado = 'MAT-V59-CAR'
              and desglose_movimientos like '%Carnets emitidos: 1%') = 2,
          'OK', 'FALLO') as resultado;

call sp_eliminar_historial_material(@u_admin_v59, @p_admin_v59, 'MAT-V59-CAR');

select 'V59-14 carnet e historial eliminados' as prueba,
       if((select count(*) from materiales where id_material = 'MAT-V59-CAR') = 0
          and (select count(*) from carnet_emitido where codigo_carnet = 'CAR-V59-001') = 0
          and (select count(*) from kardex where id_material = 'MAT-V59-CAR') = 0,
          'OK', 'FALLO') as resultado;

-- ============================================================
-- V59-15: la vista de control de stock sigue sin diferencias.
-- ============================================================
select 'V59-15 stock consistente' as prueba,
       if((select count(*) from v_control_stock where diferencia <> 0) = 0,
          'OK', 'FALLO') as resultado;

-- Limpieza de las notificaciones de prueba (el material ya no existe).
delete from notificaciones_sistema
 where id_material_eliminado in ('MAT-V59-DEL', 'MAT-V59-SIN', 'MAT-V59-CAR');
