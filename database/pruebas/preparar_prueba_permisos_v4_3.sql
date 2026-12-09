-- ============================================================
-- preparar_prueba_permisos_v4_3.sql
-- SOLO para inventario_rrhh_prueba y cuentas locales temporales.
-- Ejecutar como root DESPUES de la regresion v5.
-- Genera dos claves aleatorias y las muestra UNA VEZ en la consola.
-- No copiar las claves al repositorio ni enviarlas por chat.
-- ============================================================

drop user if exists 'prueba_operacion_v43'@'localhost';
drop user if exists 'prueba_administracion_v43'@'localhost';
drop role if exists 'rol_prueba_operacion_v43';
drop role if exists 'rol_prueba_administracion_v43';

create role 'rol_prueba_operacion_v43';
create role 'rol_prueba_administracion_v43';

grant select on inventario_rrhh_prueba.materiales
    to 'rol_prueba_operacion_v43';
grant select on inventario_rrhh_prueba.v_bienes_estado
    to 'rol_prueba_operacion_v43';
grant select on inventario_rrhh_prueba.v_ultima_visita_empleado
    to 'rol_prueba_operacion_v43';
grant select on inventario_rrhh_prueba.v_visitas_pendientes_firma
    to 'rol_prueba_operacion_v43';

grant execute on procedure inventario_rrhh_prueba.sp_registrar_visita
    to 'rol_prueba_operacion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_registrar_visita_idempotente
    to 'rol_prueba_operacion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_registrar_merma
    to 'rol_prueba_operacion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_adjuntar_comprobante
    to 'rol_prueba_operacion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_buscar_visitas
    to 'rol_prueba_operacion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_listar_constancia_carnets
    to 'rol_prueba_operacion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_listar_inventario_mensual
    to 'rol_prueba_operacion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_obtener_credenciales
    to 'rol_prueba_operacion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_listar_personal_turno
    to 'rol_prueba_operacion_v43';

grant 'rol_prueba_operacion_v43' to 'rol_prueba_administracion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_crear_material_inicial
    to 'rol_prueba_administracion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_crear_usuario
    to 'rol_prueba_administracion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_crear_primer_administrador
    to 'rol_prueba_administracion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_cambiar_estado_usuario
    to 'rol_prueba_administracion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_listar_usuarios
    to 'rol_prueba_administracion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_cambiar_clave
    to 'rol_prueba_administracion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_actualizar_usuario
    to 'rol_prueba_administracion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_crear_personal_atencion
    to 'rol_prueba_administracion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_actualizar_personal_atencion
    to 'rol_prueba_administracion_v43';
grant execute on procedure inventario_rrhh_prueba.sp_cambiar_estado_personal_atencion
    to 'rol_prueba_administracion_v43';

-- MySQL devuelve cada clave generada en pantalla. Guardala solo mientras
-- dura esta prueba: el script de limpieza elimina ambas cuentas.
create user 'prueba_operacion_v43'@'localhost' identified by random password;
create user 'prueba_administracion_v43'@'localhost' identified by random password;

grant 'rol_prueba_operacion_v43' to 'prueba_operacion_v43'@'localhost';
grant 'rol_prueba_administracion_v43' to 'prueba_administracion_v43'@'localhost';
set default role all to 'prueba_operacion_v43'@'localhost';
set default role all to 'prueba_administracion_v43'@'localhost';

show grants for 'rol_prueba_operacion_v43';
show grants for 'rol_prueba_administracion_v43';
show grants for 'prueba_operacion_v43'@'localhost';
show grants for 'prueba_administracion_v43'@'localhost';
