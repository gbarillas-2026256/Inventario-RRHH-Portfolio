-- ============================================================
-- v5_12_endurecer_cuenta_demo.sql
-- Desactiva la cuenta publica de demostracion en la base activa.
--
-- Motivacion (auditoria 2026-12-07, H-01 y H-02):
--   - Tester_TxT tenia rol DESARROLLADOR y podia escribir en produccion.
--   - Su hash y su clave estaban publicados en el repositorio.
--   - v5_11 reactivaba la cuenta en cada reejecucion.
--
-- Esta migracion:
--   1. Marca la cuenta como inactiva y eliminada (no puede iniciar sesion).
--   2. Sustituye el hash por un marcador invalido para que la clave anterior
--      no pueda reutilizarse aunque alguien reactive la fila por error.
--   3. Es idempotente: se puede ejecutar varias veces.
--
-- La cuenta demo ya no se provisiona activa en produccion. Para una demo
-- local, crear una cuenta nueva cuyo usuario empiece con 'Tester' desde la
-- pantalla de Administracion o con un script externo. La clave se define en
-- ese momento y no se versiona.
--
-- Despues de aplicar esta migracion, reaplicar 07_permisos_plantilla.sql si
-- en la misma ventana se recrearon procedimientos (v5_13).
-- ============================================================

update usuarios
   set activo = false,
       eliminado = true,
       password_hash = '__HASH_BCRYPT_DEMO__'
 where usuario = 'Tester_TxT';

select 'v5_12 cuenta demo deshabilitada' as migracion,
       row_count() as filas_actualizadas;
