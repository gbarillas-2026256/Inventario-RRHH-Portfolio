-- ============================================================
-- pruebas_t5_compras.sql  (T5)
-- Compras, ingresos, devoluciones, bitacora y extravios.
-- SOLO sobre inventario_rrhh_prueba. Requiere v5_4 y v5_5 aplicados.
-- Ejecutar con mysql --force: los casos "ESPERADO: ERROR" fallan a proposito.
-- Resultado correcto: ninguna fila T5-xx con resultado FALLO.
-- ============================================================
use inventario_rrhh_prueba;

select id_usuario, id_persona into @u, @p
  from usuarios
 where usuario = 'admin_v48' and activo = true
 limit 1;

select cantidad_material into @stock0 from materiales where id_material = 'MAT-001';
set @prov = null;
set @sol = null;
set @ds = null;
set @ing1 = null;
set @ing2 = null;
set @ing3 = null;
set @ing4 = null;
set @di1 = null;
set @di2 = null;
set @di3 = null;
set @di4 = null;
set @dev1 = null;
set @dev2 = null;

-- T5-01 ESPERADO: OK. Crear proveedor.
call sp_crear_proveedor(@u, @p, 'Proveedor T5', 'Contacto T5', '5555-5555',
                        't5@example.com', 'Direccion T5', @prov);
select 'T5-01 crear proveedor' as prueba,
       if(@prov is not null and @prov > 0, 'OK', 'FALLO') as resultado,
       @prov as detalle;

-- T5-02 ESPERADO: OK. Crear solicitud con una linea de 10 MAT-001.
set @lineas_sol = json_array(
    json_object('id_material', 'MAT-001', 'cantidad', 10, 'marca', 'T5')
);
call sp_crear_solicitud_compra(@u, @p, @prov, null, 'Solicitud T5', true,
                              @lineas_sol, @sol);
select id_detalle_solicitud into @ds
  from detalle_solicitud_compra
 where id_solicitud_compra = @sol and id_material = 'MAT-001';
select 'T5-02 crear solicitud' as prueba,
       if(@sol is not null and @sol > 0 and @ds is not null, 'OK', 'FALLO') as resultado,
       concat('solicitud=', @sol, '; linea=', @ds) as detalle;

-- T5-03 ESPERADO: ERROR. No se puede ingresar sin solicitud existente.
set @ingresos_antes = (select count(*) from ingresos);
call sp_registrar_ingreso(@u, @p, 999999, 'Sin solicitud',
    json_array(json_object('id_detalle_solicitud', @ds, 'id_material', 'MAT-001',
                           'cantidad', 1, 'estado_material', 'BUEN_ESTADO',
                           'material_adicional', 0)), @ing_sin);
select 'T5-03 ingreso sin solicitud rechazado' as prueba,
       if((select count(*) from ingresos) = @ingresos_antes and @ing_sin is null,
          'OK', 'FALLO') as resultado,
       (select count(*) from ingresos) - @ingresos_antes as detalle;

-- T5-04 ESPERADO: OK. Recepcion parcial de 4 de 10; stock +4.
call sp_registrar_ingreso(@u, @p, @sol, 'Parcial T5',
    json_array(json_object('id_detalle_solicitud', @ds, 'id_material', 'MAT-001',
                           'cantidad', 4, 'estado_material', 'BUEN_ESTADO',
                           'material_adicional', 0)), @ing1);
select id_detalle_ingreso into @di1
  from detalle_ingreso
 where id_ingreso = @ing1 and id_detalle_solicitud = @ds;
select 'T5-04 recepcion parcial' as prueba,
       if(@ing1 > 0 and @di1 > 0
          and (select estado from solicitudes_compra where id_solicitud_compra = @sol) = 'RECIBIDA_PARCIAL'
          and (select cantidad_material from materiales where id_material = 'MAT-001') = @stock0 + 4,
          'OK', 'FALLO') as resultado,
       concat('ingreso=', @ing1, '; detalle=', @di1, '; stock=',
              (select cantidad_material from materiales where id_material = 'MAT-001')) as detalle;

-- T5-05 ESPERADO: ERROR. Sobre-recepcion normal (7 > 6 pendiente) rechazada.
set @ingresos_antes = (select count(*) from ingresos);
call sp_registrar_ingreso(@u, @p, @sol, 'Sobre-recepcion T5',
    json_array(json_object('id_detalle_solicitud', @ds, 'id_material', 'MAT-001',
                           'cantidad', 7, 'estado_material', 'BUEN_ESTADO',
                           'material_adicional', 0)), @ing_over);
select 'T5-05 sobre-recepcion normal rechazada' as prueba,
       if((select count(*) from ingresos) = @ingresos_antes and @ing_over is null,
          'OK', 'FALLO') as resultado,
       (select count(*) from ingresos) - @ingresos_antes as detalle;

-- T5-06 ESPERADO: OK. La sobre-recepcion solo se acepta como material adicional.
call sp_registrar_ingreso(@u, @p, @sol, 'Adicional T5',
    json_array(json_object('id_material', 'MAT-001', 'cantidad', 2,
                           'estado_material', 'BUEN_ESTADO',
                           'material_adicional', 1)), @ing2);
select id_detalle_ingreso into @di2
  from detalle_ingreso
 where id_ingreso = @ing2 and material_adicional = 1;
select 'T5-06 material adicional aceptado' as prueba,
       if(@ing2 > 0 and @di2 > 0
          and (select cantidad_material from materiales where id_material = 'MAT-001') = @stock0 + 6,
          'OK', 'FALLO') as resultado,
       concat('ingreso=', @ing2, '; detalle=', @di2) as detalle;

-- T5-07 ESPERADO: OK. Completar las 6 unidades restantes; solicitud RECIBIDA.
call sp_registrar_ingreso(@u, @p, @sol, 'Completa T5',
    json_array(json_object('id_detalle_solicitud', @ds, 'id_material', 'MAT-001',
                           'cantidad', 6, 'estado_material', 'BUEN_ESTADO',
                           'material_adicional', 0)), @ing3);
select id_detalle_ingreso into @di3
  from detalle_ingreso
 where id_ingreso = @ing3 and id_detalle_solicitud = @ds;
select 'T5-07 recepcion completa' as prueba,
       if(@ing3 > 0 and @di3 > 0
          and (select estado from solicitudes_compra where id_solicitud_compra = @sol) = 'RECIBIDA'
          and (select cantidad_material from materiales where id_material = 'MAT-001') = @stock0 + 12,
          'OK', 'FALLO') as resultado,
       concat('ingreso=', @ing3, '; detalle=', @di3) as detalle;

-- T5-08 ESPERADO: OK. Devolucion BUEN_ESTADO: stock -1 y kardex con id_devolucion
-- (sin id_detalle_ingreso, que es lo que exige ck_kardex_origen).
call sp_registrar_devolucion_proveedor(@u, @p, @di1, 1, 'Devolucion T5 buena', @dev1);
select 'T5-08 devolucion BUEN_ESTADO' as prueba,
       if(@dev1 > 0
          and (select cantidad_material from materiales where id_material = 'MAT-001') = @stock0 + 11
          and (select count(*) from kardex
                where id_devolucion = @dev1
                  and tipo_movimiento = 'DEVOLUCION_PROVEEDOR'
                  and id_detalle_ingreso is null) = 1,
          'OK', 'FALLO') as resultado,
       concat('devolucion=', @dev1, '; stock=',
              (select cantidad_material from materiales where id_material = 'MAT-001')) as detalle;

-- T5-09 ESPERADO: ERROR. No se puede devolver mas de lo que queda en la linea.
call sp_registrar_devolucion_proveedor(@u, @p, @di1, 4, 'Exceso T5', @dev_over);
select 'T5-09 sobre-devolucion rechazada' as prueba,
       if(@dev_over is null, 'OK', 'FALLO') as resultado,
       @dev_over as detalle;

-- T5-10 ESPERADO: OK. Ingreso MAL_ESTADO: no toca stock; devolucion tampoco.
call sp_registrar_ingreso(@u, @p, @sol, 'Malo T5',
    json_array(json_object('id_material', 'MAT-001', 'cantidad', 1,
                           'estado_material', 'MAL_ESTADO',
                           'material_adicional', 1)), @ing4);
select id_detalle_ingreso into @di4
  from detalle_ingreso
 where id_ingreso = @ing4 and material_adicional = 1;
call sp_registrar_devolucion_proveedor(@u, @p, @di4, 1, 'Devolucion T5 mala', @dev2);
select 'T5-10 MAL_ESTADO no mueve stock' as prueba,
       if(@ing4 > 0 and @dev2 > 0
          and (select cantidad_material from materiales where id_material = 'MAT-001') = @stock0 + 11
          and (select count(*) from kardex where id_devolucion = @dev2) = 0,
          'OK', 'FALLO') as resultado,
       concat('ingreso=', @ing4, '; devolucion=', @dev2) as detalle;

-- T5-11 ESPERADO: OK. Bitacora con proveedor, solicitud, ingresos y devoluciones.
select count(*) into @bitacora_t5
  from bitacora
 where modulo = 'COMPRAS'
   and ((entidad = 'proveedores' and id_entidad = cast(@prov as char))
     or (entidad = 'solicitudes_compra' and id_entidad = cast(@sol as char))
     or (entidad = 'ingresos' and id_entidad in (cast(@ing1 as char), cast(@ing2 as char),
                                                 cast(@ing3 as char), cast(@ing4 as char)))
     or (entidad = 'devoluciones_proveedor' and id_entidad in (cast(@dev1 as char), cast(@dev2 as char))));
select 'T5-11 bitacora de compras' as prueba,
       if(@bitacora_t5 >= 8, 'OK', 'FALLO') as resultado,
       @bitacora_t5 as detalle;

-- T5-12 ESPERADO: OK. Kardex de devolucion con origen coherente.
select 'T5-12 origen kardex devolucion' as prueba,
       if(count(*) = 0, 'OK', 'FALLO') as resultado,
       count(*) as detalle
  from kardex
 where tipo_movimiento = 'DEVOLUCION_PROVEEDOR'
   and (id_devolucion is null or id_detalle_ingreso is not null
        or id_detalle_visita is not null or id_merma is not null);

-- T5-13 ESPERADO: OK. Stock y kardex cuadran en toda la base de prueba.
select 'T5-13 stock vs kardex' as prueba,
       if(count(*) = 0, 'OK', 'FALLO') as resultado,
       count(*) as detalle
  from v_control_stock
 where diferencia <> 0;

-- T5-14 ESPERADO: OK. Las consultas de bitacora y extravios responden.
call sp_listar_bitacora(@u, 'COMPRAS', null, null);
call sp_listar_extravios(@u, null, null);
