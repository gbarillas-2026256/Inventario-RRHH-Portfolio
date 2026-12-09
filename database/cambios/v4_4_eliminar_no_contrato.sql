-- ============================================================
-- v4_4_eliminar_no_contrato.sql
-- Elimina el dato que RR.HH. ya no utiliza para carnets.
-- Requiere v4.3. Ejecutar UNA vez sobre la base activa.
-- ADVERTENCIA: descarta definitivamente los valores historicos de
-- visitas.no_contrato. Respaldar antes de aplicarlo en produccion.
-- Despues ejecutar 08, 09 y 07_permisos_plantilla.sql.
-- ============================================================

-- Se reemplazan primero para que ninguna vista dependa de la columna.
create or replace view v_ultima_visita_empleado as
select v.empleado_id, v.renglon, v.nombre_1, v.nombre_2, v.apellido_1, v.apellido_2,
       v.ubicacion_fisica, v.telefono, v.fecha_visita, v.id_visita
  from visitas v
 where v.id_visita = (select max(v2.id_visita) from visitas v2 where v2.empleado_id = v.empleado_id);

create or replace view v_visitas_pendientes_firma as
select v.id_visita, v.fecha_visita, v.empleado_id, v.renglon,
       v.nombre_1, v.nombre_2, v.apellido_1, v.apellido_2, v.id_persona as id_persona_atendio
  from visitas v
 where not exists (select 1 from visita_documento d where d.id_visita = v.id_visita);

-- La version anterior exigia contrato dentro de esta restriccion.
alter table visitas
    drop check ck_visitas_texto,
    add constraint ck_visitas_texto check (char_length(trim(empleado_id)) > 0
                                         and char_length(trim(nombre_1)) > 0
                                         and char_length(trim(apellido_1)) > 0
                                         and char_length(trim(ubicacion_fisica)) > 0);

-- MySQL 8.0 no admite DROP COLUMN IF EXISTS. La sentencia preparada permite
-- usar este mismo archivo tanto en v4.3 (la columna existe) como al crear
-- una base nueva v4.4 (la columna ya no existe).
set @v4_4_sql := if(
    exists (
        select 1
          from information_schema.columns
         where table_schema = database()
           and table_name = 'visitas'
           and column_name = 'no_contrato'
    ),
    'alter table visitas drop column no_contrato',
    'do 0'
);
prepare v4_4_eliminar_columna from @v4_4_sql;
execute v4_4_eliminar_columna;
deallocate prepare v4_4_eliminar_columna;
