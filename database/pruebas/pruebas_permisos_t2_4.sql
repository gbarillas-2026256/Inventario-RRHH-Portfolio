-- ============================================================
-- pruebas_permisos_t2_4.sql  (T2.4)
-- Comprueba que 07_permisos_plantilla.sql y cambios/v5_2_endurecimiento_permisos_y_clave.sql QUITAN a
-- 'operacion' los procedimientos administrativos (el fallo que se detecto: la comprobacion previa al
-- REVOKE nunca coincidia y el permiso se conservaba en silencio).
-- SOLO sobre inventario_rrhh_prueba y roles de prueba (rol_prueba_inv_*). Usa las copias de prueba\
-- generadas por pruebas\preparar_copias_prueba.ps1, que cambian el nombre de la base y de los roles.
-- Requiere: scripts 08 a 19 ya creados en la base de prueba; ejecutar como root (lee mysql.procs_priv).
-- Patron: ARREGLAR (darle a operacion el permiso indebido) -> ACTUAR (correr el script) -> COMPROBAR.
-- Resultado correcto: ninguna fila con FALLO. Las filas PA00 y PB00 confirman que el arreglo se aplico.
-- ============================================================
use inventario_rrhh_prueba;

drop role if exists 'rol_prueba_inv_operacion', 'rol_prueba_inv_administracion';
create role 'rol_prueba_inv_operacion', 'rol_prueba_inv_administracion';

-- ---------- A. 07_permisos_plantilla.sql ----------
-- ARREGLAR: estado malo (operacion con permisos administrativos).
grant execute on procedure inventario_rrhh_prueba.sp_cambiar_clave           to 'rol_prueba_inv_operacion';
grant execute on procedure inventario_rrhh_prueba.sp_ajustar_stock_material  to 'rol_prueba_inv_operacion';
grant execute on procedure inventario_rrhh_prueba.sp_cambiar_estado_material to 'rol_prueba_inv_operacion';
grant execute on procedure inventario_rrhh_prueba.sp_cambiar_estado_reporte  to 'rol_prueba_inv_operacion';

-- PA00 ESPERADO: OK, 4 (si sale FALLO el arreglo no se aplico y la prueba no vale)
select 'PA00 estado malo sembrado' as prueba, if(count(*) = 4, 'OK', 'FALLO') as resultado, count(*) as detalle
  from mysql.procs_priv
 where replace(Db, '\\', '') = 'inventario_rrhh_prueba' and User = 'rol_prueba_inv_operacion' and Host = '%'
   and Routine_type = 'PROCEDURE'
   and Routine_name in ('sp_cambiar_clave', 'sp_ajustar_stock_material', 'sp_cambiar_estado_material', 'sp_cambiar_estado_reporte');

-- ACTUAR
source prueba/07_permisos_plantilla.sql;

-- PA01 ESPERADO: OK, 0 (operacion ya no puede ejecutar ninguno de los 4)
select 'PA01 operacion sin permisos administrativos' as prueba, if(count(*) = 0, 'OK', 'FALLO') as resultado, count(*) as detalle
  from mysql.procs_priv
 where replace(Db, '\\', '') = 'inventario_rrhh_prueba' and User = 'rol_prueba_inv_operacion' and Host = '%'
   and Routine_type = 'PROCEDURE'
   and Routine_name in ('sp_cambiar_clave', 'sp_ajustar_stock_material', 'sp_cambiar_estado_material', 'sp_cambiar_estado_reporte');

-- PA02 ESPERADO: OK, 2 (operacion conserva lo operativo)
select 'PA02 operacion conserva sus procedimientos' as prueba, if(count(*) = 2, 'OK', 'FALLO') as resultado, count(*) as detalle
  from mysql.procs_priv
 where replace(Db, '\\', '') = 'inventario_rrhh_prueba' and User = 'rol_prueba_inv_operacion' and Host = '%'
   and Routine_type = 'PROCEDURE' and find_in_set('Execute', Proc_priv) > 0
   and Routine_name in ('sp_registrar_visita_idempotente', 'sp_reabrir_reporte_observado');

-- PA03 ESPERADO: OK, 5 (administracion tiene directamente los 4 + sp_crear_usuario)
select 'PA03 administracion tiene los administrativos' as prueba, if(count(*) = 5, 'OK', 'FALLO') as resultado, count(*) as detalle
  from mysql.procs_priv
 where replace(Db, '\\', '') = 'inventario_rrhh_prueba' and User = 'rol_prueba_inv_administracion' and Host = '%'
   and Routine_type = 'PROCEDURE' and find_in_set('Execute', Proc_priv) > 0
   and Routine_name in ('sp_cambiar_clave', 'sp_ajustar_stock_material', 'sp_cambiar_estado_material',
                        'sp_cambiar_estado_reporte', 'sp_crear_usuario');

-- PA04 ESPERADO: OK, 1 (administracion hereda el rol de operacion)
select 'PA04 administracion hereda operacion' as prueba, if(count(*) = 1, 'OK', 'FALLO') as resultado, count(*) as detalle
  from mysql.role_edges
 where FROM_USER = 'rol_prueba_inv_operacion' and TO_USER = 'rol_prueba_inv_administracion';

-- PA05 ESPERADO: OK, 0 (operacion solo lee 4 objetos: materiales y 3 vistas; nunca usuarios, kardex, visitas, etc.)
select 'PA05 operacion sin lecturas extra' as prueba, if(count(*) = 0, 'OK', 'FALLO') as resultado, count(*) as detalle
  from mysql.tables_priv
 where replace(Db, '\\', '') = 'inventario_rrhh_prueba' and User = 'rol_prueba_inv_operacion' and Host = '%'
   and Table_name not in ('materiales', 'v_bienes_estado', 'v_ultima_visita_empleado', 'v_visitas_pendientes_firma');

-- PA06 ESPERADO: OK, 0 (los roles no tienen permisos globales ni a nivel de base)
select 'PA06 roles sin permisos globales ni de base' as prueba,
       if((select count(*) from mysql.db where User in ('rol_prueba_inv_operacion', 'rol_prueba_inv_administracion')) = 0
          and (select count(*) from mysql.user
                where User in ('rol_prueba_inv_operacion', 'rol_prueba_inv_administracion')
                  and (Select_priv = 'Y' or Insert_priv = 'Y' or Update_priv = 'Y' or Delete_priv = 'Y'
                       or Drop_priv = 'Y' or Execute_priv = 'Y')) = 0, 'OK', 'FALLO') as resultado,
       0 as detalle;

-- PA07 ESPERADO: OK, 0 (todo lo concedido a los roles apunta a un procedimiento o funcion que existe)
select 'PA07 grants sobre rutinas existentes' as prueba, if(count(*) = 0, 'OK', 'FALLO') as resultado, count(*) as detalle
  from mysql.procs_priv p
  left join information_schema.routines r
    on r.routine_schema = replace(p.Db, '\\', '')
   and r.routine_name = p.Routine_name
 where p.User in ('rol_prueba_inv_operacion', 'rol_prueba_inv_administracion') and r.routine_name is null;

show grants for 'rol_prueba_inv_operacion';

-- ---------- B. cambios/v5_2_endurecimiento_permisos_y_clave.sql ----------
-- ARREGLAR: operacion vuelve a recibir tres de los permisos indebidos.
-- (sp_cambiar_clave no se usa aqui: v5_2 la elimina y recrea, y eso borraria el permiso aunque el REVOKE fallara.)
grant execute on procedure inventario_rrhh_prueba.sp_ajustar_stock_material  to 'rol_prueba_inv_operacion';
grant execute on procedure inventario_rrhh_prueba.sp_cambiar_estado_material to 'rol_prueba_inv_operacion';
grant execute on procedure inventario_rrhh_prueba.sp_cambiar_estado_reporte  to 'rol_prueba_inv_operacion';

-- PB00 ESPERADO: OK, 3
select 'PB00 estado malo sembrado' as prueba, if(count(*) = 3, 'OK', 'FALLO') as resultado, count(*) as detalle
  from mysql.procs_priv
 where replace(Db, '\\', '') = 'inventario_rrhh_prueba' and User = 'rol_prueba_inv_operacion' and Host = '%'
   and Routine_type = 'PROCEDURE'
   and Routine_name in ('sp_ajustar_stock_material', 'sp_cambiar_estado_material', 'sp_cambiar_estado_reporte');

-- ACTUAR
source prueba/v5_2_endurecimiento_permisos_y_clave.sql;

-- PB01 ESPERADO: OK, 0
select 'PB01 v5_2 quita los permisos a operacion' as prueba, if(count(*) = 0, 'OK', 'FALLO') as resultado, count(*) as detalle
  from mysql.procs_priv
 where replace(Db, '\\', '') = 'inventario_rrhh_prueba' and User = 'rol_prueba_inv_operacion' and Host = '%'
   and Routine_type = 'PROCEDURE'
   and Routine_name in ('sp_cambiar_clave', 'sp_ajustar_stock_material', 'sp_cambiar_estado_material', 'sp_cambiar_estado_reporte');

-- PB02 ESPERADO: OK, 1 (sp_cambiar_clave recreada y concedida de nuevo a administracion)
select 'PB02 administracion conserva sp_cambiar_clave' as prueba, if(count(*) = 1, 'OK', 'FALLO') as resultado, count(*) as detalle
  from mysql.procs_priv
 where replace(Db, '\\', '') = 'inventario_rrhh_prueba' and User = 'rol_prueba_inv_administracion' and Host = '%'
   and Routine_type = 'PROCEDURE' and Routine_name = 'sp_cambiar_clave' and find_in_set('Execute', Proc_priv) > 0;

-- PB03 ESPERADO: OK, 1 (operacion sigue pudiendo reabrir reportes observados)
select 'PB03 operacion conserva sp_reabrir_reporte_observado' as prueba, if(count(*) = 1, 'OK', 'FALLO') as resultado, count(*) as detalle
  from mysql.procs_priv
 where replace(Db, '\\', '') = 'inventario_rrhh_prueba' and User = 'rol_prueba_inv_operacion' and Host = '%'
   and Routine_type = 'PROCEDURE' and Routine_name = 'sp_reabrir_reporte_observado' and find_in_set('Execute', Proc_priv) > 0;

-- Limpieza: quita los roles de prueba (y con ellos todos sus permisos).
drop role if exists 'rol_prueba_inv_operacion', 'rol_prueba_inv_administracion';
