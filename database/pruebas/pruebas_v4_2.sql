-- ============================================================
-- pruebas_v4_2.sql
-- Requiere una inventario_rrhh_prueba v4.1 a la que ya se aplico:
--   source cambios/v4_2_carnets_livianos_y_mermas.sql;
-- Ejecutar con mysql --force. Deben aparecer 6 errores esperados.
-- ============================================================
use inventario_rrhh_prueba;

-- ---------- BASE ----------
insert into personal_atencion (nombre_completo) values ('Persona v42');
set @p42 := last_insert_id();
insert into usuarios (usuario, password_hash, rol, id_persona)
values ('dev_v42', 'hash-de-prueba', 'DESARROLLADOR', @p42);
set @u42 := last_insert_id();

insert into materiales (id_material, nombre_material, cantidad_material, es_carnet)
values ('CARNET-V42', 'Carnet en blanco de prueba v42', 0, true),
       ('PAPEL-V42', 'Papel de prueba v42', 0, false);

-- Stock inicial verificable: entra primero al kardex y despues se refleja en materiales.
insert into kardex (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior, motivo, id_usuario, id_persona)
values ('CARNET-V42', 'AJUSTE', 10, 0, 10, 'Carga inicial prueba v42', @u42, @p42);
update materiales set cantidad_material = 10 where id_material = 'CARNET-V42';

-- V01 ESPERADO: OK. El renglon conserva ceros a la izquierda.
insert into visitas (id_usuario, id_persona, empleado_id, renglon, nombre_1, apellido_1, ubicacion_fisica)
values (@u42, @p42, '11042', '011', 'Ana', 'Prueba', 'RRHH');
set @v42 := last_insert_id();

-- V02 ESPERADO: ERROR 3819. El renglon debe tener tres digitos.
insert into visitas (id_usuario, id_persona, empleado_id, renglon, nombre_1, apellido_1, ubicacion_fisica)
values (@u42, @p42, '11043', '11', 'Error', 'Renglon', 'RRHH');

-- V03 ESPERADO: OK. Entrega un carnet y registra su codigo al emitirlo.
insert into detalle_visita (id_visita, id_material, tipo_movimiento, cantidad)
values (@v42, 'CARNET-V42', 'ENTREGA', 1);
set @d42 := last_insert_id();
insert into carnet_emitido (id_detalle_entrega, codigo_carnet, id_usuario, id_persona, id_persona_impresion)
values (@d42, 'CARNET-V42-001', @u42, @p42, @p42);
set @c42 := last_insert_id();
insert into kardex (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior, id_detalle_visita, id_usuario, id_persona)
values ('CARNET-V42', 'ENTREGA', -1, 10, 9, @d42, @u42, @p42);
update materiales set cantidad_material = 9 where id_material = 'CARNET-V42';

-- V04 ESPERADO: ERROR 1062. Un codigo emitido no se reutiliza.
start transaction;
insert into visitas (id_usuario, id_persona, empleado_id, renglon, nombre_1, apellido_1, ubicacion_fisica)
values (@u42, @p42, '11044', '022', 'Luis', 'Prueba', 'RRHH');
set @v42b := last_insert_id();
insert into detalle_visita (id_visita, id_material, tipo_movimiento, cantidad)
values (@v42b, 'CARNET-V42', 'ENTREGA', 1);
set @d42b := last_insert_id();
insert into carnet_emitido (id_detalle_entrega, codigo_carnet, id_usuario, id_persona, id_persona_impresion)
values (@d42b, 'CARNET-V42-001', @u42, @p42, @p42);
rollback;

-- V05 ESPERADO: ERROR 1644. Un carnet no puede asociarse a una entrega de papel.
start transaction;
insert into detalle_visita (id_visita, id_material, tipo_movimiento, cantidad)
values (@v42, 'PAPEL-V42', 'ENTREGA', 1);
set @d_papel42 := last_insert_id();
insert into carnet_emitido (id_detalle_entrega, codigo_carnet, id_usuario, id_persona, id_persona_impresion)
values (@d_papel42, 'CARNET-V42-002', @u42, @p42, @p42);
rollback;

-- V06 ESPERADO: OK. Una impresion fallida descuenta el carnet como MERMA.
insert into mermas (id_material, cantidad, codigo_carnet, motivo, id_usuario, id_persona)
values ('CARNET-V42', 1, 'CARNET-V42-003', 'Impresion fallida', @u42, @p42);
set @m42 := last_insert_id();
insert into kardex (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior, id_merma, id_usuario, id_persona)
values ('CARNET-V42', 'MERMA', -1, 9, 8, @m42, @u42, @p42);
update materiales set cantidad_material = 8 where id_material = 'CARNET-V42';

-- V07 ESPERADO: ERROR 1644. La merma no puede restar una cantidad distinta.
start transaction;
insert into mermas (id_material, cantidad, codigo_carnet, motivo, id_usuario, id_persona)
values ('CARNET-V42', 1, 'CARNET-V42-004', 'Segunda impresion fallida', @u42, @p42);
set @m42_incorrecta := last_insert_id();
insert into kardex (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior, id_merma, id_usuario, id_persona)
values ('CARNET-V42', 'MERMA', -2, 8, 6, @m42_incorrecta, @u42, @p42);
rollback;

-- V08 ESPERADO: ERROR 1644. La emision de un carnet es inmutable.
update carnet_emitido set codigo_carnet = 'CARNET-V42-X' where id_carnet = @c42;

-- V09 ESPERADO: ERROR 1644. La merma es inmutable.
delete from mermas where id_merma = @m42;

-- V10 ESPERADO: sin diferencias; CARNET-V42 = 8.
select id_material, cantidad_material from materiales where id_material = 'CARNET-V42';
select * from v_control_stock where diferencia <> 0;

-- V11 ESPERADO: 18 tablas, 30 triggers, 4 vistas.
select (select count(*) from information_schema.tables where table_schema = 'inventario_rrhh_prueba' and table_type = 'BASE TABLE') as tablas,
       (select count(*) from information_schema.triggers where trigger_schema = 'inventario_rrhh_prueba') as triggers,
       (select count(*) from information_schema.views where table_schema = 'inventario_rrhh_prueba') as vistas;
