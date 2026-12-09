-- ============================================================
-- v5_7_fn_administrador_activo_id.sql
-- Agrega un chequeo de diagnostico que devuelve el id del primer
-- administrador activo (0 si no hay), sin exponer nombres ni hashes.
--
-- Se usa en ReportesTest y en ComprasT5IntegrationTest para
-- eliminar el acoplamiento a id_usuario=2 / id_persona=2.
--
-- Se ejecuta sobre la base activa. Despues hay que reaplicar
-- 07_permisos_plantilla.sql o, como minimo, el grant de esta funcion.
-- ============================================================

drop function if exists fn_administrador_activo_id;
delimiter $$
create function fn_administrador_activo_id()
returns int unsigned
reads sql data
begin
    declare v_id int unsigned default 0;
    select min(id_usuario) into v_id
      from usuarios
     where activo = true
       and rol in ('ENCARGADO', 'DESARROLLADOR')
       and usuario <> 'carga_inicial';
    return coalesce(v_id, 0);
end$$
delimiter ;

grant execute on function fn_administrador_activo_id
    to 'rol_inventario_operacion';
