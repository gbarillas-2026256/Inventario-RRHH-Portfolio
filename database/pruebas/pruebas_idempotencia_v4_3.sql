-- ============================================================
-- pruebas_idempotencia_v4_3.sql
-- Requiere v4.4, 08, 09 y las pruebas v4.2 ya ejecutadas.
-- El mismo UUID debe producir una sola visita y una sola salida de stock.
-- ============================================================

use inventario_rrhh_prueba;

set @uuid_visita := '8b42e731-82de-4b0d-9c2d-1b2e77cf5342';
set @lineas_idempotentes := json_array(
    json_object(
        'id_material', 'CARNET-V42',
        'tipo_movimiento', 'ENTREGA',
        'cantidad', 1,
        'codigo_carnet', 'CARNET-V42-012',
        'id_persona_impresion', @p
    )
);

-- I01 ESPERADO: OK. Primera confirmacion: crea una visita y descuenta una unidad.
call sp_registrar_visita_idempotente(
    @uuid_visita, @u, @p, '11047', '029', 'Ana', null, 'Idempotente', null,
    'RRHH', null, @lineas_idempotentes, @visita_idempotente_1
);

-- I02 ESPERADO: OK. Mismo UUID: devuelve la misma visita y no descuenta otra unidad.
call sp_registrar_visita_idempotente(
    @uuid_visita, @u, @p, '11047', '029', 'Ana', null, 'Idempotente', null,
    'RRHH', null, @lineas_idempotentes, @visita_idempotente_2
);

-- I03 ESPERADO: una fila, ambos IDs iguales, una visita, una linea y stock 5.
select @visita_idempotente_1 as primera_llamada,
       @visita_idempotente_2 as reintento,
       (select count(*) from visitas where uuid_operacion = @uuid_visita) as visitas,
       (select count(*) from detalle_visita where id_visita = @visita_idempotente_1) as lineas,
       (select cantidad_material from materiales where id_material = 'CARNET-V42') as stock_carnets;

-- I04 ESPERADO: cero filas.
select * from v_control_stock where diferencia <> 0;
