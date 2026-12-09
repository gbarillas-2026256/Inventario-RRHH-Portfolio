-- ============================================================
-- limpiar_prueba_permisos_v4_3.sql
-- Elimina SOLO las cuentas y roles temporales exactos de esta prueba.
-- Ejecutar como root al terminar la verificacion manual.
-- ============================================================

drop user if exists 'prueba_operacion_v43'@'localhost';
drop user if exists 'prueba_administracion_v43'@'localhost';
drop role if exists 'rol_prueba_operacion_v43';
drop role if exists 'rol_prueba_administracion_v43';
