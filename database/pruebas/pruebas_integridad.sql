-- ============================================================
-- pruebas_integridad.sql  (v4)
-- Demuestra cada mejora M1 a M8. SOLO para una base DESECHABLE (los triggers impiden borrar lo que se inserta aqui).
-- Como crear la base desechable (terminal, parado en la carpeta padre):
--   for f in 01_crear_bd 02_tablas 03_relaciones_indices_restricciones 04_triggers_integridad 05_vistas; do
--     sed 's/inventario_recursos_humanos_in4av/inventario_rrhh_prueba/g' $f.sql | mysql -u root -p ; done
--   sed 's/inventario_recursos_humanos_in4av/inventario_rrhh_prueba/g' pruebas/pruebas_integridad.sql | mysql --force -u root -p -t
-- IMPORTANTE: correr con --force. Las pruebas marcadas "ESPERADO: ERROR" fallan A PROPOSITO; sin --force el cliente se detiene en la primera.
-- Al terminar: drop database inventario_rrhh_prueba;  (decision manual)
-- Un resultado correcto = cada prueba marcada ESPERADO: ERROR muestra un error, y las marcadas ESPERADO: OK no.
-- ============================================================
use inventario_rrhh_prueba;

-- ---------- DATOS BASE ----------
insert into personal_atencion (nombre_completo) values ('Persona de Prueba');
set @p := last_insert_id();
insert into usuarios (usuario, password_hash, rol, id_persona)
values ('prueba_dev', 'hash-de-prueba', 'DESARROLLADOR', @p);
set @u := last_insert_id();
insert into materiales (id_material, nombre_material) values ('MAT-001', 'Lapicero azul');

-- [M4] stock inicial como AJUSTE (stock_anterior 0 -> 100) y luego se refleja en materiales
insert into kardex (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior, motivo, id_usuario, id_persona)
values ('MAT-001', 'AJUSTE', 100, 0, 100, 'Carga inicial de prueba', @u, @p);
update materiales set cantidad_material = 100 where id_material = 'MAT-001';

-- ---------- [M4] Cadena de saldos ----------
-- T01 ESPERADO: ERROR 1644 "stock_anterior no coincide" (el stock real es 100, no 50)
insert into kardex (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior, motivo, id_usuario, id_persona)
values ('MAT-001', 'AJUSTE', 10, 50, 60, 'Saldo anterior inventado', @u, @p);

-- ---------- ENTREGA correcta y su kardex ----------
insert into visitas (id_usuario, id_persona, empleado_id, nombre_1, apellido_1, ubicacion_fisica)
values (@u, @p, '11012', 'Ana', 'Lopez', 'Departamento de Recursos Humanos');
set @v1 := last_insert_id();
insert into detalle_visita (id_visita, id_material, tipo_movimiento, cantidad) values (@v1, 'MAT-001', 'ENTREGA', 10);
set @d_ent := last_insert_id();

-- T02 ESPERADO: ERROR 1644 (el kardex dice 9 pero la linea entrego 10)
insert into kardex (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior, id_detalle_visita, id_usuario, id_persona)
values ('MAT-001', 'ENTREGA', -9, 100, 91, @d_ent, @u, @p);

-- T03 ESPERADO: OK (entrega 10: 100 -> 90)
insert into kardex (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior, id_detalle_visita, id_usuario, id_persona)
values ('MAT-001', 'ENTREGA', -10, 100, 90, @d_ent, @u, @p);
update materiales set cantidad_material = 90 where id_material = 'MAT-001';

-- T04 ESPERADO: 0 filas (stock_en_tabla = stock_segun_kardex = 90)
select * from v_control_stock where diferencia <> 0;

-- ---------- EXTRAVIO / denuncia ----------
-- T05 ESPERADO: ERROR 3819 (EXTRAVIO sin numero de denuncia)
insert into detalle_visita (id_visita, id_material, tipo_movimiento, cantidad) values (@v1, 'MAT-001', 'EXTRAVIO', 1);

-- ---------- [M2] Devolucion del empleado ligada a su entrega ----------
insert into visitas (id_usuario, id_persona, empleado_id, nombre_1, apellido_1, ubicacion_fisica)
values (@u, @p, '11012', 'Ana', 'Lopez', 'Departamento de Recursos Humanos');
set @v2 := last_insert_id();

-- T06 ESPERADO: ERROR 1644 (devuelve 11 y solo se entregaron 10)
insert into detalle_visita (id_visita, id_material, tipo_movimiento, cantidad, id_detalle_origen)
values (@v2, 'MAT-001', 'DEVOLUCION_EMPLEADO', 11, @d_ent);

-- T07 ESPERADO: OK (devuelve 4 de los 10)
insert into detalle_visita (id_visita, id_material, tipo_movimiento, cantidad, id_detalle_origen)
values (@v2, 'MAT-001', 'DEVOLUCION_EMPLEADO', 4, @d_ent);

-- T08 ESPERADO: ERROR 3819 (id_detalle_origen solo se permite en DEVOLUCION_EMPLEADO)
insert into detalle_visita (id_visita, id_material, tipo_movimiento, cantidad, id_detalle_origen)
values (@v2, 'MAT-001', 'ENTREGA', 1, @d_ent);

-- T09 ESPERADO: ERROR 1644 (otro ID de empleado no puede devolver la entrega de 11012)
insert into visitas (id_usuario, id_persona, empleado_id, nombre_1, apellido_1, ubicacion_fisica)
values (@u, @p, '99999', 'Otro', 'Empleado', 'Otra oficina');
set @v3 := last_insert_id();
insert into detalle_visita (id_visita, id_material, tipo_movimiento, cantidad, id_detalle_origen)
values (@v3, 'MAT-001', 'DEVOLUCION_EMPLEADO', 1, @d_ent);

-- ---------- [M3] Inmutabilidad ----------
-- T10 ESPERADO: ERROR 1644 (visitas es inmutable)
update visitas set nombre_1 = 'Cambiado' where id_visita = @v1;
-- T11 ESPERADO: ERROR 1644 (kardex es inmutable)
delete from kardex where id_material = 'MAT-001' limit 1;
-- T12 ESPERADO: OK (el catalogo SI se edita; solo el historial es inmutable)
update materiales set nombre_material = 'Lapicero azul punta fina' where id_material = 'MAT-001';

-- ---------- [M1] Ingreso y devolucion al proveedor ----------
insert into solicitudes_compra (id_usuario, id_persona, solicitado_a) values (@u, @p, 'Paqueteria');
insert into ingresos (id_solicitud_compra, id_usuario, id_persona) values (last_insert_id(), @u, @p);
set @i1 := last_insert_id();
insert into detalle_ingreso (id_ingreso, id_material, cantidad, estado_material) values (@i1, 'MAT-001', 5,  'MAL_ESTADO');
set @di_mal := last_insert_id();
insert into detalle_ingreso (id_ingreso, id_material, cantidad, estado_material) values (@i1, 'MAT-001', 20, 'BUEN_ESTADO');
set @di_bien := last_insert_id();

-- T13 ESPERADO: ERROR 1644 (una linea MAL_ESTADO nunca entro al stock: no puede sumarlo)
insert into kardex (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior, id_detalle_ingreso, id_usuario, id_persona)
values ('MAT-001', 'INGRESO', 5, 90, 95, @di_mal, @u, @p);

-- T14 ESPERADO: OK (la linea BUEN_ESTADO suma 20: 90 -> 110)
insert into kardex (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior, id_detalle_ingreso, id_usuario, id_persona)
values ('MAT-001', 'INGRESO', 20, 90, 110, @di_bien, @u, @p);
update materiales set cantidad_material = 110 where id_material = 'MAT-001';

-- T15 ESPERADO: OK (devolver al proveedor las 5 en MAL_ESTADO: queda constancia y NO toca el stock)
insert into devoluciones_proveedor (id_usuario, id_persona, proveedor, id_detalle_ingreso, cantidad, motivo)
values (@u, @p, 'Proveedor Prueba', @di_mal, 5, 'Llegaron danadas');
set @dev_mal := last_insert_id();

-- T16 ESPERADO: ERROR 1644 (esa devolucion no puede restar stock: la linea no sumo stock)
insert into kardex (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior, id_devolucion, id_usuario, id_persona)
values ('MAT-001', 'DEVOLUCION_PROVEEDOR', -5, 110, 105, @dev_mal, @u, @p);

-- T17 ESPERADO: ERROR 1644 (se devolverian 25 y la linea ingreso 20)
insert into devoluciones_proveedor (id_usuario, id_persona, proveedor, id_detalle_ingreso, cantidad, motivo)
values (@u, @p, 'Proveedor Prueba', @di_bien, 25, 'Exceso');

-- ---------- [M7] Reportes ----------
-- T18 ESPERADO: ERROR 3819 (un reporte DIARIO exige periodo)
insert into reportes (id_emisor, tipo_reporte, titulo) values (@u, 'DIARIO', 'Reporte diario sin periodo');
-- T19 ESPERADO: OK
insert into reportes (id_emisor, tipo_reporte, titulo, periodo_inicio, periodo_fin)
values (@u, 'DIARIO', 'Reporte diario 2026-10-28', '2026-10-28', '2026-10-28');
set @r_diario := last_insert_id();
-- T20 ESPERADO: OK (transicion valida PENDIENTE -> APROBADO)
update reportes set estado = 'APROBADO' where id_reporte = @r_diario;
-- T21 ESPERADO: ERROR 1644 (un reporte APROBADO no se modifica)
update reportes set titulo = 'Titulo cambiado' where id_reporte = @r_diario;

-- ---------- [M6] Bien faltante y su reporte ----------
insert into bienes (no_bien, fecha_cargo, denominacion, descripcion, valor)
values ('PRUEBA-1', '2026-10-08', 'UPS', 'Bien de prueba', 100.00);
insert into reportes (id_emisor, tipo_reporte, titulo) values (@u, 'OTRO', 'Reporte que NO es de tipo FALTA');
set @r_otro := last_insert_id();
insert into reportes (id_emisor, tipo_reporte, titulo) values (@u, 'FALTA', 'Faltante PRUEBA-1');
set @r_falta := last_insert_id();

-- T22 ESPERADO: ERROR 1644 (el reporte enlazado no es de tipo FALTA)
insert into verificaciones_bien (no_bien, id_usuario, id_persona, verificacion, id_reporte)
values ('PRUEBA-1', @u, @p, 'FALTANTE', @r_otro);
-- T23 ESPERADO: OK
insert into verificaciones_bien (no_bien, id_usuario, id_persona, verificacion, id_reporte)
values ('PRUEBA-1', @u, @p, 'FALTANTE', @r_falta);
-- T24 ESPERADO: 1 fila con verificacion = FALTANTE
select no_bien, verificacion, estado_fisico, id_reporte from v_bienes_estado where no_bien = 'PRUEBA-1';

-- ---------- [M5] y [M8] ----------
-- T25 ESPERADO: ERROR 1452 (la persona 9999 no existe en el catalogo: ya no se puede escribir un nombre libre)
insert into visitas (id_usuario, id_persona, empleado_id, nombre_1, apellido_1, ubicacion_fisica)
values (@u, 9999, '1', 'X', 'Y', 'Z');
-- T26 ESPERADO: una sola columna llamada activo en usuarios (user_status ya no existe)
select column_name from information_schema.columns
 where table_schema = 'inventario_rrhh_prueba' and table_name = 'usuarios' and column_name in ('activo', 'user_status');

-- ---------- Resumen final ----------
-- ESPERADO: 0 filas (todo cuadra) y stock de MAT-001 = 110
select * from v_control_stock where diferencia <> 0;
select id_material, cantidad_material from materiales;
