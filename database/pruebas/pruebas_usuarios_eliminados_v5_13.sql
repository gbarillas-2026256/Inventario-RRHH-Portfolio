-- ============================================================
-- pruebas_usuarios_eliminados_v5_13.sql
-- Verifica que la eliminacion logica sea efectiva:
--   - el usuario eliminado no aparece en el listado;
--   - no puede iniciar sesion;
--   - no puede reactivarse, actualizarse ni cambiar de clave;
--   - su nombre de usuario no se reutiliza;
--   - la funcion de administrador activo excluye eliminados.
-- Requiere v5_13 y las pruebas previas (admin_v48).
-- Las llamadas marcadas como ERROR 1644 son esperadas; la regresion se
-- ejecuta con --force para continuar.
-- ============================================================
use inventario_rrhh_prueba;

set @prefijo_hash_v513 := concat(char(36), '2a', char(36), '12', char(36));
set @hash_v513 := concat(@prefijo_hash_v513, repeat('V', 53));
set @hash_v513_nuevo := concat(char(36), '2b', char(36), '12', char(36), repeat('W', 53));

-- V513-01: el usuario nuevo aparece como activo y no eliminado.
call sp_crear_usuario(
    @u_admin_v48, @p_admin_v48,
    'Usuario eliminado v513', 'usuario_eliminado_v513',
    @hash_v513, 'OPERADOR', @u_eliminado_v513
);
select 'V513-01 usuario creado' as prueba,
       if((select count(*) from usuarios
            where id_usuario = @u_eliminado_v513
              and activo = true
              and eliminado = false) = 1,
          'OK', 'FALLO') as resultado;

-- V513-02: la eliminacion logica marca activo=false y eliminado=true.
call sp_eliminar_usuario(@u_admin_v48, @p_admin_v48, @u_eliminado_v513);
select 'V513-02 eliminacion logica' as prueba,
       if((select count(*) from usuarios
            where id_usuario = @u_eliminado_v513
              and activo = false
              and eliminado = true) = 1,
          'OK', 'FALLO') as resultado;

-- V513-03: el usuario eliminado no puede iniciar sesion.
-- ESPERADO: cero filas.
call sp_obtener_credenciales('usuario_eliminado_v513');

-- V513-04: el usuario eliminado no aparece en el listado administrativo.
-- ESPERADO: la salida no incluye usuario_eliminado_v513.
call sp_listar_usuarios(@u_admin_v48, @p_admin_v48);

-- V513-05: no se puede reactivar.
-- ESPERADO: ERROR 1644.
call sp_cambiar_estado_usuario(@u_admin_v48, @p_admin_v48, @u_eliminado_v513, true);

-- V513-06: no se puede actualizar.
-- ESPERADO: ERROR 1644.
call sp_actualizar_usuario(
    @u_admin_v48, @p_admin_v48, @u_eliminado_v513,
    'usuario_eliminado_v513', 'OPERADOR'
);

-- V513-07: no se puede cambiar la clave.
-- ESPERADO: ERROR 1644.
call sp_cambiar_clave(@u_admin_v48, @p_admin_v48, @u_eliminado_v513, @hash_v513_nuevo);

-- V513-08: tras los intentos fallidos sigue eliminado y con su clave original.
select 'V513-08 sin cambios tras intentos' as prueba,
       if((select count(*) from usuarios
            where id_usuario = @u_eliminado_v513
              and activo = false
              and eliminado = true
              and password_hash = @hash_v513) = 1,
          'OK', 'FALLO') as resultado;

-- V513-09: el nombre de usuario de un eliminado no se reutiliza.
-- ESPERADO: ERROR 1644 y una sola fila historica.
call sp_crear_usuario(
    @u_admin_v48, @p_admin_v48,
    'Usuario eliminado repetido', 'usuario_eliminado_v513',
    @hash_v513, 'OPERADOR', @u_repetido_v513
);
select 'V513-09 nombre no reutilizado' as prueba,
       if((select count(*) from usuarios where usuario = 'usuario_eliminado_v513') = 1,
          'OK', 'FALLO') as resultado;

-- V513-10: un administrador eliminado no cuenta como administrador activo.
set @hash_admin_v513 := concat(@prefijo_hash_v513, repeat('X', 53));
call sp_crear_usuario(
    @u_admin_v48, @p_admin_v48,
    'Administrador eliminado v513', 'admin_eliminado_v513',
    @hash_admin_v513, 'DESARROLLADOR', @u_admin_eliminado_v513
);
call sp_eliminar_usuario(@u_admin_v48, @p_admin_v48, @u_admin_eliminado_v513);
select 'V513-10 funcion excluye eliminados' as prueba,
       if(fn_administrador_activo_id() <> 0
          and fn_administrador_activo_id() <> @u_admin_eliminado_v513,
          'OK', 'FALLO') as resultado;
