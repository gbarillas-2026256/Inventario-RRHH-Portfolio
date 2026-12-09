-- ============================================================
-- pruebas_eliminar_material_v5_8.sql
-- Pruebas de la eliminacion fisica de materiales sin historial y
-- de las notificaciones auditadas para ENCARGADO/DESARROLLADOR.
--
-- SOLO para inventario_rrhh_prueba. Se ejecuta despues de
-- pruebas_material_inicial_v4_7.sql, que crea MAT-V47 con kardex.
--
-- IDs deterministas del bootstrap de la regresion:
--   carga_inicial = usuario 1 / persona 1
--   admin_v48     = usuario 2 / persona 2 (DESARROLLADOR)
-- ============================================================

use inventario_rrhh_prueba;

set @u_admin_v58 := 2;
set @p_admin_v58 := 2;

-- Limpieza de una corrida anterior.
delete from notificaciones_sistema where id_material_eliminado = 'MAT-V58-DEL';
delete from materiales where id_material = 'MAT-V58-DEL';

-- V58-00: alta sin stock inicial (no genera kardex).
call sp_crear_material_inicial(
    @u_admin_v58, @p_admin_v58,
    'MAT-V58-DEL', 'Material temporal prueba v5.8',
    0, false, null, 'Alta de prueba v5.8 sin stock'
);

select 'V58-00 material creado sin kardex' as prueba,
       if((select count(*) from materiales where id_material = 'MAT-V58-DEL') = 1
          and (select count(*) from kardex where id_material = 'MAT-V58-DEL') = 0,
          'OK', 'FALLO') as resultado;

-- V58-01: eliminacion fisica correcta.
call sp_eliminar_material(@u_admin_v58, @p_admin_v58, 'MAT-V58-DEL');

select 'V58-01 material eliminado' as prueba,
       if((select count(*) from materiales where id_material = 'MAT-V58-DEL') = 0,
          'OK', 'FALLO') as resultado;

-- V58-02: se generan dos notificaciones, una por rol destinatario.
select 'V58-02 dos notificaciones por rol' as prueba,
       if((select count(*) from notificaciones_sistema
            where id_material_eliminado = 'MAT-V58-DEL'
              and tipo = 'ELIMINACION_MATERIAL') = 2
          and (select count(*) from notificaciones_sistema
                where id_material_eliminado = 'MAT-V58-DEL'
                  and destinatario_rol = 'ENCARGADO') = 1
          and (select count(*) from notificaciones_sistema
                where id_material_eliminado = 'MAT-V58-DEL'
                  and destinatario_rol = 'DESARROLLADOR') = 1,
          'OK', 'FALLO') as resultado;

-- V58-03: snapshot completo de quien elimino, rol, fecha, material y codigo.
select 'V58-03 snapshot completo' as prueba,
       if((select count(*) from notificaciones_sistema
            where id_material_eliminado = 'MAT-V58-DEL'
              and usuario_elimino = 'admin_v48'
              and nombre_persona_elimino is not null
              and rol_usuario_elimino = 'DESARROLLADOR'
              and fecha_evento is not null
              and detalle like '%MAT-V58-DEL%'
              and detalle like '%Material temporal prueba v5.8%') = 2,
          'OK', 'FALLO') as resultado;

-- V58-04: el desarrollador marca su notificacion como leida.
set @n_dev_v58 := (
    select id_notificacion
      from notificaciones_sistema
     where id_material_eliminado = 'MAT-V58-DEL'
       and destinatario_rol = 'DESARROLLADOR'
     limit 1
);

call sp_marcar_notificacion_leida(@u_admin_v58, @n_dev_v58);

select 'V58-04 notificacion marcada leida' as prueba,
       if((select count(*) from notificaciones_sistema
            where id_notificacion = @n_dev_v58
              and leido = true
              and fecha_lectura is not null) = 1,
          'OK', 'FALLO') as resultado;

-- V58-05: ocultar la notificacion revisada sin borrar la auditoria.
call sp_eliminar_notificacion(@u_admin_v58, @n_dev_v58);

select 'V58-05 notificacion ocultada' as prueba,
       if((select count(*) from notificaciones_sistema
            where id_notificacion = @n_dev_v58
              and eliminado = true) = 1,
          'OK', 'FALLO') as resultado;

-- V58-06: un material con stock o kardex no se puede eliminar.
-- ERROR 1644 esperado; la regresion se ejecuta con mysql --force.
call sp_eliminar_material(@u_admin_v58, @p_admin_v58, 'MAT-V47');

select 'V58-06 rechaza material con historial' as prueba,
       if((select count(*) from materiales where id_material = 'MAT-V47') = 1,
          'OK', 'FALLO') as resultado;

-- Limpieza de las notificaciones de esta prueba.
delete from notificaciones_sistema where id_material_eliminado = 'MAT-V58-DEL';
