-- ============================================================
-- migracion_desde_v2.sql  (ARCHIVADO — NO EJECUTAR)
-- ESTRATEGIA: MIGRACION POR COPIA. Nunca modifica ni borra la base v2.
--   * La base nueva (inventario_recursos_humanos_in4av) se crea aparte y la v2 queda intacta como respaldo.
--   * Este archivo NO contiene DROP, TRUNCATE ni DELETE. Si algo sale mal, se descarta la base NUEVA a mano
--     (decision humana) y se vuelve a empezar: la v2 nunca se tocó.
--   * El historial de movimientos de la v2 NO se importa al kardex: la v2 queda archivada y el stock entra
--     como un AJUSTE "carga inicial" por material. (Si se quisiera importar historial, se hace aparte.)
-- Ejecutar paso por paso, en un cliente donde se vea el resultado de cada SELECT.
-- El DDL v2 ya fue localizado, pero el diagnostico no encontro una base ni
-- datos v2 para importar. La plantilla se conserva solo como referencia:
-- si aparece un respaldo real, se debe crear una migracion nueva y especifica
-- para ese respaldo, despues de revisarlo.
-- ============================================================

-- ---------- PASO 0. RESPALDO (en la terminal, no en SQL) ----------
--   mysqldump --single-transaction --routines --triggers -u root -p NOMBRE_BD_V2 > respaldo_v2_2026-10-28.sql
-- Verificar que el archivo existe y pesa mas de 0 bytes ANTES de seguir.

-- ---------- PASO 1. PRECHEQUEO (solo lecturas) ----------
set @bd_v2   := 'CAMBIAR_NOMBRE_BD_V2';                   -- nombre real de la base v2
set @bd_v4   := 'inventario_recursos_humanos_in4av';

-- 1a. Deben existir las dos o solo la v2. Si ya existe la v4 con tablas, DETENERSE (ver paso 2).
select schema_name from information_schema.schemata where schema_name in (@bd_v2, @bd_v4);

-- 1b. Inventario de lo que hay en la v2 (tablas y filas aproximadas).
select table_name, table_rows from information_schema.tables where table_schema = @bd_v2 order by table_name;

-- 1c. Si la v4 ya tiene tablas, esto devuelve filas y NO se debe continuar sin revisar.
select table_name from information_schema.tables where table_schema = @bd_v4;

-- ---------- PASO 2. CREAR LA BASE NUEVA (archivos 01 a 05; el 06 se corre al final) ----------
-- Ejecutar 01_crear_bd.sql, 02, 03, 04 y 05 en ese orden. Si 02 falla con error 1050 (tabla ya existe),
-- la base destino NO esta vacia: detenerse y revisar. No se resuelve con DROP.
-- Nota: si la v2 se llama igual que la v4, NO continuar: usar otro nombre para la v4.

use inventario_recursos_humanos_in4av;

-- ---------- PASO 3. PERSONA Y USUARIO DE MIGRACION ----------
-- Las filas del kardex exigen un usuario y una persona. Se usa una persona explicita para que se vea de donde vino el stock.
insert into personal_atencion (nombre_completo) values ('MIGRACION v2 a v4');
set @id_persona_mig := last_insert_id();

-- El primer usuario DESARROLLADOR se crea desde Java (el hash lo genera la app) o, solo para migrar, con un hash de relleno
-- que NO sirve para iniciar sesion. Cambiarlo desde la app despues.
insert into usuarios (usuario, password_hash, nombre_completo, rol)
values ('migracion', '!sin-acceso!', 'Usuario de migracion (no inicia sesion)', 'DESARROLLADOR');
set @id_usuario_mig := last_insert_id();

-- ---------- PASO 4. COPIAR CATALOGOS ----------
-- [COMPLETAR v2] usuarios de la v2 -> usuarios (v4). Las contrasenas de la v2 NO se copian: se pide restablecer desde la app.
-- insert into usuarios (usuario, password_hash, nombre_completo, rol, activo)
-- select <columna_usuario_v2>, '!restablecer!', <columna_nombre_v2>, 'OPERADOR', 1
--   from CAMBIAR_NOMBRE_BD_V2.<tabla_usuarios_v2>;

-- [COMPLETAR v2] materiales de la v2 -> materiales (v4), con cantidad 0: el stock entra por kardex en el paso 5.
-- Se guarda el stock de la v2 en una tabla temporal (desaparece al cerrar la sesion).
-- create temporary table tmp_stock_v2 as
-- select <id_material_v2> as id_material, <cantidad_v2> as cantidad
--   from CAMBIAR_NOMBRE_BD_V2.<tabla_materiales_v2>;
-- insert into materiales (id_material, nombre_material, cantidad_material, precio_material, activo)
-- select <id_material_v2>, <nombre_v2>, 0, <precio_v2_o_NULL>, 1
--   from CAMBIAR_NOMBRE_BD_V2.<tabla_materiales_v2>;

-- ---------- PASO 5. STOCK INICIAL COMO AJUSTE EN EL KARDEX ----------
-- El trigger de kardex exige que stock_anterior sea el stock real: por eso los materiales se copiaron con 0.
-- insert into kardex (id_material, tipo_movimiento, cantidad_movimiento, stock_anterior, stock_posterior,
--                     motivo, id_usuario, id_persona)
-- select t.id_material, 'AJUSTE', t.cantidad, 0, t.cantidad,
--        'Carga inicial desde v2 (2026-10-28)', @id_usuario_mig, @id_persona_mig
--   from tmp_stock_v2 t
--  where t.cantidad > 0;
--
-- update materiales m join tmp_stock_v2 t on t.id_material = m.id_material
--    set m.cantidad_material = t.cantidad;

-- ---------- PASO 6. VERIFICACION (todo debe cuadrar antes de usar la base) ----------
-- 6a. Misma cantidad de materiales que la v2:
-- select (select count(*) from CAMBIAR_NOMBRE_BD_V2.<tabla_materiales_v2>) as materiales_v2,
--        (select count(*) from materiales)                                   as materiales_v4;
-- 6b. Stock total igual:
-- select (select sum(<cantidad_v2>) from CAMBIAR_NOMBRE_BD_V2.<tabla_materiales_v2>) as stock_v2,
--        (select sum(cantidad_material) from materiales)                              as stock_v4;
-- 6c. Coherencia tabla vs kardex: no debe devolver filas.
-- select * from v_control_stock where diferencia <> 0;

-- ---------- PASO 7. CARGA DE BIENES ----------
-- Ejecutar 06_carga_inicial_bienes.sql. Debe dar 60 bienes y 152687.24.

-- ---------- PASO 8. CIERRE ----------
-- La base v2 queda como archivo de solo consulta. NO se borra desde este script.
-- Cuando el departamento confirme (por escrito) que ya no la necesita, se archiva el respaldo del paso 0 y
-- la baja de la v2 la decide una persona, fuera de este archivo.
