-- ============================================================
-- pruebas_v4_4_no_contrato.sql
-- Requiere v4.4, 08 y 09. Ejecutar con mysql --force.
-- N03 produce ERROR 1054 esperado: la columna no debe existir.
-- ============================================================
use inventario_rrhh_prueba;

-- N01 ESPERADO: 0.
select count(*) as columnas_no_contrato
  from information_schema.columns
 where table_schema = database()
   and table_name = 'visitas'
   and column_name = 'no_contrato';

-- N02 ESPERADO: 0.
select count(*) as parametros_no_contrato
  from information_schema.parameters
 where specific_schema = database()
   and parameter_name = 'p_no_contrato';

-- N03 ESPERADO: ERROR 1054 (columna desconocida).
select no_contrato from visitas limit 1;
