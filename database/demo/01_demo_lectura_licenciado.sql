-- Demo de solo lectura para la base principal.
-- No crea, modifica ni elimina información.

USE inventario_recursos_humanos_in4av;

SELECT
    (SELECT COUNT(*)
       FROM information_schema.tables
      WHERE table_schema = DATABASE()
        AND table_type = 'BASE TABLE') AS tablas,
    (SELECT COUNT(*)
       FROM information_schema.triggers
      WHERE trigger_schema = DATABASE()) AS triggers,
    (SELECT COUNT(*)
       FROM information_schema.views
      WHERE table_schema = DATABASE()) AS vistas,
    (SELECT COUNT(*)
       FROM information_schema.routines
      WHERE routine_schema = DATABASE()
        AND routine_type = 'PROCEDURE') AS procedimientos;

SELECT id_material, nombre_material, cantidad_material, es_carnet, precio_material
  FROM materiales
 WHERE id_material = 'MAT-DEMO-01';

CALL sp_listar_inventario_mensual(CURDATE());

SELECT *
  FROM v_control_stock
 WHERE diferencia <> 0;
