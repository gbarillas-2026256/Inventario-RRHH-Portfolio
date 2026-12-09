-- ============================================================
-- 05_vistas.sql  (v4.1)
-- Consultas reutilizables. Ninguna crea tablas ni guarda datos: son solo SELECT con nombre.
--   v_bienes_estado              estado actual de cada bien (viene de la v3)
--   v_control_stock        [M4]  compara materiales.cantidad_material contra la suma del kardex
--   v_ultima_visita_empleado     la visita mas reciente de cada ID de empleado (sugerencia de datos, sin tabla nueva)
--   v_visitas_pendientes_firma [F2] visitas que todavia no tienen su comprobante firmado escaneado
-- Requiere 04_triggers_integridad.sql.
-- ============================================================

use inventario_recursos_humanos_in4av;

-- Estado actual de cada bien = su ultima verificacion (PENDIENTE si no tiene ninguna).
create view v_bienes_estado as
select b.no_bien, b.denominacion, b.descripcion, b.no_serie, b.valor,
       coalesce(v.verificacion, 'PENDIENTE') as verificacion,
       v.estado_fisico, v.fecha_verificacion, v.observaciones, v.id_reporte
  from bienes b
  left join verificaciones_bien v
    on v.id_verificacion = (select max(v2.id_verificacion)
                              from verificaciones_bien v2
                             where v2.no_bien = b.no_bien);

-- [M4] Control de coherencia del stock. Toda fila con diferencia <> 0 es un error que hay que investigar.
-- Importante: el stock inicial debe entrar al kardex como AJUSTE ("carga inicial"); si no, aparecera como diferencia.
create view v_control_stock as
select m.id_material,
       m.nombre_material,
       m.cantidad_material                                      as stock_en_tabla,
       cast(coalesce(sum(k.cantidad_movimiento), 0) as signed)  as stock_segun_kardex,
       cast(m.cantidad_material as signed)
         - cast(coalesce(sum(k.cantidad_movimiento), 0) as signed) as diferencia
  from materiales m
  left join kardex k on k.id_material = m.id_material
 group by m.id_material, m.nombre_material, m.cantidad_material;

-- Datos de la visita mas reciente por ID de empleado. La app la consulta al teclear el ID
-- (where empleado_id = ?) para sugerir nombre y ubicacion y evitar duplicados por digitacion.
-- v4.2 agrega renglon y vuelve a crear esta vista; v4.4 conserva esa version.
create view v_ultima_visita_empleado as
select v.empleado_id, v.nombre_1, v.nombre_2, v.apellido_1, v.apellido_2,
       v.ubicacion_fisica, v.telefono, v.fecha_visita, v.id_visita
  from visitas v
 where v.id_visita = (select max(v2.id_visita) from visitas v2 where v2.empleado_id = v.empleado_id);

-- [F2] Visitas pendientes de comprobante firmado (el escaneo se sube despues de confirmar la visita).
-- No lee la imagen: solo revisa si existe al menos una fila en visita_documento.
create view v_visitas_pendientes_firma as
select v.id_visita, v.fecha_visita, v.empleado_id,
       v.nombre_1, v.nombre_2, v.apellido_1, v.apellido_2, v.id_persona as id_persona_atendio
  from visitas v
 where not exists (select 1 from visita_documento d where d.id_visita = v.id_visita);

-- Verificacion rapida: deben ser 4 vistas.
select count(*) as vistas
  from information_schema.views
 where table_schema = 'inventario_recursos_humanos_in4av';
