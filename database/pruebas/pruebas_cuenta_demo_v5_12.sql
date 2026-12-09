-- ============================================================
-- pruebas_cuenta_demo_v5_12.sql
-- Verifica que la cuenta demo historica quede deshabilitada y que no
-- pueda iniciar sesion, reactivarse ni administrarse.
-- Requiere v5_10, v5_11, v5_12 y las pruebas previas (admin_v48).
-- Las llamadas marcadas como ERROR 1644 son esperadas; la regresion se
-- ejecuta con --force para continuar.
-- ============================================================
use inventario_rrhh_prueba;

select 'V512-01 cuenta demo deshabilitada' as prueba,
       if((select count(*) from usuarios
            where usuario = 'Tester_TxT'
              and activo = false
              and eliminado = true
              and password_hash = '__HASH_BCRYPT_DEMO__') = 1,
          'OK', 'FALLO') as resultado;

-- ESPERADO: cero filas. La cuenta no puede iniciar sesion.
call sp_obtener_credenciales('Tester_TxT');

-- ESPERADO: la lista administrativa no incluye Tester_TxT.
call sp_listar_usuarios(@u_admin_v48, @p_admin_v48);

set @u_demo_v512 := (select id_usuario from usuarios where usuario = 'Tester_TxT');

-- ESPERADO: ERROR 1644. No se puede reactivar una cuenta eliminada.
call sp_cambiar_estado_usuario(@u_admin_v48, @p_admin_v48, @u_demo_v512, true);

-- ESPERADO: ERROR 1644. No se puede actualizar una cuenta eliminada.
call sp_actualizar_usuario(@u_admin_v48, @p_admin_v48, @u_demo_v512, 'Tester_TxT', 'OPERADOR');

-- ESPERADO: ERROR 1644. No se puede cambiar la clave de una cuenta eliminada.
set @hash_demo_v512 := concat(char(36), '2a', char(36), '12', char(36), repeat('Z', 53));
call sp_cambiar_clave(@u_admin_v48, @p_admin_v48, @u_demo_v512, @hash_demo_v512);

select 'V512-02 cuenta demo sigue deshabilitada' as prueba,
       if((select count(*) from usuarios
            where usuario = 'Tester_TxT'
              and activo = false
              and eliminado = true
              and password_hash = '__HASH_BCRYPT_DEMO__') = 1,
          'OK', 'FALLO') as resultado;
