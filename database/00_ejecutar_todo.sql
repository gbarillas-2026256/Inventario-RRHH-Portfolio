-- ============================================================
-- 00_ejecutar_todo.sql  (v5.13; cliente de consola, parado en esta carpeta)
-- En Workbench "Run SQL Script" no entiende SOURCE: ejecutar los archivos
-- enumerados en este mismo orden. Solo sirve sobre una base NUEVA.
-- Una base existente se actualiza con cambios versionados, nunca con este archivo.
-- Para una base existente, aplicar solo las migraciones pendientes (ver README).
-- 07_permisos_plantilla.sql NO se incluye a proposito: lo ejecuta un administrador
-- despues de crear esquema y procedimientos para definir roles, permisos y cuentas.
-- Esquema final: post-v5.13. Incluye v5_cuentas_individuales.sql,
-- v5_4_compras_ingresos_devoluciones.sql y las migraciones de seguridad
-- v5_10 a v5_13; no editar 02_tablas.sql para adelantar esas columnas,
-- porque las migraciones fallarian por columna duplicada.
-- ============================================================
source 01_crear_bd.sql;
source 02_tablas.sql;
source 03_relaciones_indices_restricciones.sql;
source 04_triggers_integridad.sql;
source 05_vistas.sql;
source 06_carga_inicial_bienes.sql;
source cambios/v4_2_carnets_livianos_y_mermas.sql;
-- v4_3 ya esta incluido en 02_tablas.sql y 03_relaciones...; no se repite aqui.
source cambios/v4_4_eliminar_no_contrato.sql;
source cambios/v4_9_cuentas_compartidas_y_carnets.sql;
source cambios/v5_cuentas_individuales.sql;

source 08_procedimientos_operacion.sql;
source 09_procedimiento_visita_idempotente.sql;
source 10_procedimiento_constancia_carnets.sql;
source 11_procedimiento_inventario_mensual.sql;
source 12_procedimiento_material_inicial.sql;
-- v5.10 agrega usuarios.eliminado; debe ejecutarse antes de 13 para que
-- los procedimientos de usuarios puedan filtrar por esa columna.
source cambios/v5_10_eliminar_usuario.sql;
source 13_procedimientos_usuarios.sql;
source 14_procedimientos_catalogo_personal.sql;
source 15_procedimientos_bienes.sql;
source 16_procedimientos_reportes.sql;
source 17_procedimientos_ajuste_materiales.sql;
source 18_procedimientos_comprobante_y_personal.sql;
source 19_modulo_calendario_ausencias_vacaciones_v5_1.sql;
source cambios/v5_4_compras_ingresos_devoluciones.sql;
source cambios/v5_5_bitacora_y_extravio.sql;
source cambios/v5_8_eliminar_material_notificaciones.sql;
source cambios/v5_9_eliminar_historial_material.sql;
source cambios/v5_11_usuario_tester.sql;
source cambios/v5_12_endurecer_cuenta_demo.sql;
source cambios/v5_13_endurecer_usuarios_eliminados.sql;
source inicializacion/01_crear_identidad_carga_inicial.sql;

-- Resultado esperado antes de provisionar cuentas: 25 tablas, 38 triggers,
-- 4 vistas, 4 funciones y 62 procedimientos. La app completa el primer administrador.
