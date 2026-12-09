-- ============================================================
-- ejecutar_pruebas_v4_2.sql  (regresion ampliada hasta v5)
-- EJECUTA SOLO SOBRE inventario_rrhh_prueba. La elimina y la recrea.
-- No referencia ni modifica inventario_recursos_humanos_in4av.
-- Antes: powershell -File pruebas\preparar_copias_prueba.ps1   (genera database\prueba\ con copias apuntando a la base y a los roles de prueba)
-- Ejecutar desde la carpeta database con mysql --force.
-- ============================================================

drop database if exists inventario_rrhh_prueba;

-- Base v4.1 aislada.
source prueba/01_crear_bd.sql;
source prueba/02_tablas.sql;
source prueba/03_relaciones_indices_restricciones.sql;
source prueba/04_triggers_integridad.sql;
source prueba/05_vistas.sql;

-- v5.10 agrega usuarios.eliminado; debe existir antes de 13 para que los
-- procedimientos de usuarios puedan filtrar por esa columna.
source cambios/v5_10_eliminar_usuario.sql;

-- v4.8 requiere demostrar el unico bootstrap antes de crear otros usuarios.
source 13_procedimientos_usuarios.sql;
source pruebas/pruebas_primer_administrador_v4_8.sql;

-- Regresion v4 y v4.1.
source pruebas/pruebas_integridad.sql;
source pruebas/pruebas_v4_1.sql;

-- Migraciones v4.2/v4.3/v4.4 y sus reglas.
source cambios/v4_2_carnets_livianos_y_mermas.sql;
source cambios/v4_9_cuentas_compartidas_y_carnets.sql;
source cambios/v5_cuentas_individuales.sql;
source cambios/v4_3_idempotencia_visitas.sql;
source pruebas/pruebas_v4_2.sql;
source cambios/v4_4_eliminar_no_contrato.sql;

-- Procedimientos de operacion y prueba transaccional.
source 08_procedimientos_operacion.sql;
source pruebas/pruebas_procedimientos_v4_2.sql;
source 09_procedimiento_visita_idempotente.sql;
source pruebas/pruebas_idempotencia_v4_3.sql;
source pruebas/pruebas_v4_4_no_contrato.sql;
source 10_procedimiento_constancia_carnets.sql;
source pruebas/pruebas_constancia_carnets_v4_5.sql;
source 11_procedimiento_inventario_mensual.sql;
source pruebas/pruebas_inventario_mensual_v4_6.sql;
source 12_procedimiento_material_inicial.sql;
source pruebas/pruebas_material_inicial_v4_7.sql;
source 13_procedimientos_usuarios.sql;
source 14_procedimientos_catalogo_personal.sql;
source pruebas/pruebas_usuarios_v4_8.sql;
source pruebas/pruebas_usuarios_v5.sql;
source pruebas/pruebas_catalogo_y_carnets_v4_9.sql;

-- T2.4: procedimientos 15 a 19 (bienes, reportes, ajuste de stock, comprobante, calendario) y permisos por rol.
-- Cobertura nueva: si algo falla aqui, puede ser un fallo anterior que esta regresion nunca ejercito.
source 15_procedimientos_bienes.sql;
source 16_procedimientos_reportes.sql;
source 17_procedimientos_ajuste_materiales.sql;
source 18_procedimientos_comprobante_y_personal.sql;
source 19_modulo_calendario_ausencias_vacaciones_v5_1.sql;

-- T5: compras, ingresos, devoluciones, bitacora y extravios.
-- Deben existir antes de 07_permisos_plantilla.sql porque ese script concede sus rutinas.
source cambios/v5_4_compras_ingresos_devoluciones.sql;
source cambios/v5_5_bitacora_y_extravio.sql;
source pruebas/pruebas_t5_compras.sql;

-- v5.8/v5.9: eliminacion de materiales en dos pasos, historial y notificaciones.
source cambios/v5_8_eliminar_material_notificaciones.sql;
source cambios/v5_9_eliminar_historial_material.sql;
source pruebas/pruebas_eliminar_historial_material_v5_9.sql;

-- v5.10 ya se aplico antes de 13 para disponer de usuarios.eliminado.

-- v5.11/v5.12: cuenta demo deshabilitada y sin hash real.
source cambios/v5_11_usuario_tester.sql;
source cambios/v5_12_endurecer_cuenta_demo.sql;
source pruebas/pruebas_cuenta_demo_v5_12.sql;

-- v5.13: eliminacion logica efectiva (login, listado, reactivacion).
source cambios/v5_13_endurecer_usuarios_eliminados.sql;
source pruebas/pruebas_usuarios_eliminados_v5_13.sql;

-- T2.4: permisos por rol sobre todos los procedimientos, incluidos los de T5.
source pruebas/pruebas_permisos_t2_4.sql;

-- Resumen final esperado con T5, v5.8, v5.9 y v5.10: 25 tablas, 38 triggers, 4 vistas,
-- 4 funciones y 62 procedimientos.
-- El valor real lo decide esta corrida; cualquier desvio es un fallo de la regresion.
use inventario_rrhh_prueba;
select
    (select count(*) from information_schema.tables
      where table_schema = database() and table_type = 'BASE TABLE') as tablas,
    (select count(*) from information_schema.triggers
      where trigger_schema = database()) as triggers,
    (select count(*) from information_schema.views
      where table_schema = database()) as vistas,
    (select count(*) from information_schema.routines
      where routine_schema = database() and routine_type = 'FUNCTION') as funciones,
    (select count(*) from information_schema.routines
      where routine_schema = database() and routine_type = 'PROCEDURE') as procedimientos;

-- Debe devolver cero filas y el intento fallido de P02 no debe dejar visita.
select * from v_control_stock where diferencia <> 0;
select count(*) as visitas_creadas_por_error from visitas where empleado_id = '11046';
