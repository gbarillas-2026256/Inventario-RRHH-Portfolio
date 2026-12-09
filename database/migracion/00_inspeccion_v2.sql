-- ============================================================
-- 00_inspeccion_v2.sql (SOLO LECTURA: no modifica datos ni esquema)
-- Ejecutar en mysql>: source migracion/00_inspeccion_v2.sql;
-- ============================================================

-- Version del servidor y bases de datos de usuario.
select version() as version_mysql;

select schema_name as base_de_datos
  from information_schema.schemata
 where schema_name not in ('mysql', 'information_schema', 'performance_schema', 'sys')
 order by schema_name;

-- Tablas y filas APROXIMADAS (InnoDB table_rows no es conteo exacto).
select table_schema as base_de_datos, table_name as tabla, table_rows as filas_aprox, create_time as creada
  from information_schema.tables
 where table_schema not in ('mysql', 'information_schema', 'performance_schema', 'sys')
   and table_type = 'BASE TABLE'
 order by table_schema, table_name;

-- Estado del esquema actual. Una v4.1 debe tener 16 tablas, 23 triggers, 4 vistas.
-- Rutinas debe ser 0 antes de instalar los procedimientos nuevos.
select
    (select count(*) from information_schema.tables
      where table_schema = 'inventario_recursos_humanos_in4av' and table_type = 'BASE TABLE') as tablas,
    (select count(*) from information_schema.triggers
      where trigger_schema = 'inventario_recursos_humanos_in4av') as triggers,
    (select count(*) from information_schema.views
      where table_schema = 'inventario_recursos_humanos_in4av') as vistas,
    (select count(*) from information_schema.routines
      where routine_schema = 'inventario_recursos_humanos_in4av') as rutinas;

-- Conteos EXACTOS de catalogos. Se esperan 60 bienes por Q152,687.24.
select 'materiales' as tabla, count(*) as filas, coalesce(sum(cantidad_material), 0) as total_stock
  from inventario_recursos_humanos_in4av.materiales
union all
select 'bienes', count(*), cast(coalesce(sum(valor), 0) as decimal(12,2))
  from inventario_recursos_humanos_in4av.bienes;

-- Si aparece una base antigua distinta de la actual con tablas Empleados, Solicitudes,
-- materiales o usuarios, cuenta sus filas exactas sustituyendo NOMBRE_BD_V2:
-- select 'materiales' as tabla, count(*) as filas from NOMBRE_BD_V2.materiales
-- union all select 'Empleados', count(*) from NOMBRE_BD_V2.Empleados
-- union all select 'Solicitudes', count(*) from NOMBRE_BD_V2.Solicitudes
-- union all select 'usuarios', count(*) from NOMBRE_BD_V2.usuarios;
