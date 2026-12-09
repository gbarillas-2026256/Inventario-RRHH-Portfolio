-- ============================================================
-- 07_permisos_plantilla.sql  (v5.2)
-- Roles tecnicos de MySQL. Ejecutar como administrador SOLO
-- despues de crear los procedimientos que se conceden abajo.
--
-- No crea cuentas ni contrasenas: esas se provisionan fuera del
-- repositorio. Asi una clave real no termina en Git ni en un ZIP.
-- La app maneja sus roles OPERADOR, ENCARGADO y DESARROLLADOR;
-- estas dos capas tecnicas limitan lo que una credencial de MySQL
-- puede hacer si la app falla o alguien intenta usarla directamente.
-- ============================================================

use inventario_recursos_humanos_in4av;

create role if not exists 'rol_inventario_operacion';
create role if not exists 'rol_inventario_administracion';

-- Revocaciones seguras sobre 'rol_inventario_operacion' (corrige regresiones previas
-- donde operacion recibio procedimientos administrativos o lectura directa).
drop procedure if exists sp_revocar_si_existe_en_rol;
delimiter $$
create procedure sp_revocar_si_existe_en_rol(
    in p_rol varchar(64),
    in p_rutina varchar(64)
)
begin
    -- 1403: el rol no tenia ese permiso. Se ignora para que sea idempotente.
    -- (information_schema.role_routine_grants solo muestra roles habilitados para
    -- la sesion y su columna grantee no lleva host: no sirve como comprobacion.)
    declare continue handler for 1403 begin end;

    set @sql_revocar := concat(
        'revoke execute on procedure `', replace(database(), '`', '``'), '`.`',
        replace(p_rutina, '`', '``'), '` from ''', replace(p_rol, '''', ''''''), ''''
    );
    prepare stmt_revocar from @sql_revocar;
    execute stmt_revocar;
    deallocate prepare stmt_revocar;
end$$
delimiter ;

call sp_revocar_si_existe_en_rol('rol_inventario_operacion', 'sp_cambiar_clave');
call sp_revocar_si_existe_en_rol('rol_inventario_operacion', 'sp_ajustar_stock_material');
call sp_revocar_si_existe_en_rol('rol_inventario_operacion', 'sp_cambiar_estado_material');
call sp_revocar_si_existe_en_rol('rol_inventario_operacion', 'sp_cambiar_estado_reporte');
call sp_revocar_si_existe_en_rol('rol_inventario_operacion', 'sp_eliminar_material');
call sp_revocar_si_existe_en_rol('rol_inventario_operacion', 'sp_eliminar_historial_material');
call sp_revocar_si_existe_en_rol('rol_inventario_operacion', 'sp_listar_notificaciones');
call sp_revocar_si_existe_en_rol('rol_inventario_operacion', 'sp_marcar_notificacion_leida');
call sp_revocar_si_existe_en_rol('rol_inventario_operacion', 'sp_eliminar_notificacion');
drop procedure sp_revocar_si_existe_en_rol;

set @sql_revocar_catalogo_operacion := if(
    exists (
        select 1
          from information_schema.table_privileges
         where grantee = '''rol_inventario_operacion''@''%'''
           and table_schema = database()
           and table_name = 'personal_atencion'
           and privilege_type = 'SELECT'
    ),
    concat('revoke select on `', replace(database(), '`', '``'), '`.personal_atencion from ''rol_inventario_operacion'''),
    'do 0'
);
prepare stmt_revocar_catalogo_operacion from @sql_revocar_catalogo_operacion;
execute stmt_revocar_catalogo_operacion;
deallocate prepare stmt_revocar_catalogo_operacion;

-- Lecturas minimas para las pantallas ya previstas. No se concede
-- SELECT sobre usuarios, visitas, kardex ni visita_documento: el hash,
-- historial y firma se exponen solo mediante procedimientos o vistas
-- especificamente creados para cada pantalla.
grant select on inventario_recursos_humanos_in4av.materiales
    to 'rol_inventario_operacion';
grant select on inventario_recursos_humanos_in4av.v_bienes_estado
    to 'rol_inventario_operacion';
grant select on inventario_recursos_humanos_in4av.v_ultima_visita_empleado
    to 'rol_inventario_operacion';
grant select on inventario_recursos_humanos_in4av.v_visitas_pendientes_firma
    to 'rol_inventario_operacion';

-- Operacion: solo los casos de uso operativos/lectura. No hay
-- INSERT, UPDATE, DELETE, DROP ni SELECT global sobre las tablas.
grant execute on procedure inventario_recursos_humanos_in4av.sp_registrar_visita
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_registrar_visita_idempotente
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_registrar_merma
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_adjuntar_comprobante
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_obtener_comprobante_visita
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_buscar_visitas
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_constancia_carnets
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_inventario_mensual
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_obtener_credenciales
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_personal_turno
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_verificar_bien
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_historial_verificaciones_bien
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_reportes_falta_activos
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_crear_reporte
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_reabrir_reporte_observado
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_reportes
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_historial_reporte
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_eventos_calendario
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_solicitudes_ausencia
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_ausencias_mes
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_contar_dias_habiles
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_solicitar_ausencia
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_cancelar_solicitud_ausencia
    to 'rol_inventario_operacion';
grant execute on function inventario_recursos_humanos_in4av.fn_dias_habiles
    to 'rol_inventario_operacion';
grant execute on function inventario_recursos_humanos_in4av.fn_administrador_activo_id
    to 'rol_inventario_operacion';

-- Compras: operacion puede consultar solicitudes, registrar ingresos,
-- devoluciones y ver extravios; no puede crear solicitudes ni documentos.
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_proveedores
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_solicitudes_compra
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_detalle_solicitud
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_registrar_ingreso
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_ingresos
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_detalle_ingreso
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_registrar_devolucion_proveedor
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_devoluciones_proveedor
    to 'rol_inventario_operacion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_extravios
    to 'rol_inventario_operacion';

-- Administracion hereda la operacion y suma los procedimientos administrativos
-- (usuarios, catalogo, ajustes de inventario, cierre de reportes y eventos).
grant 'rol_inventario_operacion' to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_crear_material_inicial
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_ajustar_stock_material
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_cambiar_estado_material
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_eliminar_material
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_eliminar_historial_material
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_notificaciones
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_marcar_notificacion_leida
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_eliminar_notificacion
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_cambiar_estado_reporte
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_crear_usuario
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_crear_primer_administrador
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_cambiar_estado_usuario
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_eliminar_usuario
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_usuarios
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_cambiar_clave
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_actualizar_usuario
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_todo_personal_atencion
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_crear_personal_atencion
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_actualizar_personal_atencion
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_cambiar_estado_personal_atencion
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_crear_evento_calendario
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_actualizar_evento_calendario
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_eliminar_evento_calendario
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_resolver_solicitud_ausencia
    to 'rol_inventario_administracion';

-- Compras: creacion de proveedores, solicitudes, documentos y bitacora.
grant execute on procedure inventario_recursos_humanos_in4av.sp_crear_proveedor
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_crear_solicitud_compra
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_adjuntar_documento_solicitud
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_documentos_solicitud
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_obtener_documento_solicitud
    to 'rol_inventario_administracion';
grant execute on procedure inventario_recursos_humanos_in4av.sp_listar_bitacora
    to 'rol_inventario_administracion';

-- Provisionamiento manual (usar contrasenas distintas, fuera de Git):
--   create user 'inventario_operacion'@'HOST_PERMITIDO' identified by '...';
--   create user 'inventario_administracion'@'HOST_PERMITIDO' identified by '...';
--   grant 'rol_inventario_operacion'      to 'inventario_operacion'@'HOST_PERMITIDO';
--   grant 'rol_inventario_administracion' to 'inventario_administracion'@'HOST_PERMITIDO';
--   set default role all to 'inventario_operacion'@'HOST_PERMITIDO';
--   set default role all to 'inventario_administracion'@'HOST_PERMITIDO';
-- Sustituir HOST_PERMITIDO por localhost durante desarrollo o por el rango
-- LAN concreto al instalar. No usar '%' sin una razon y revision explicitas.
