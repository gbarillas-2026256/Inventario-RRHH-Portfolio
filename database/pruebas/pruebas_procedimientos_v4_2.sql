-- ============================================================
-- pruebas_procedimientos_v4_2.sql
-- Requiere que inventario_rrhh_prueba ya tenga v4.4, 08 y pruebas_v4_2.sql.
-- Ejecutar con mysql --force. Debe aparecer un error esperado (codigo repetido).
-- ============================================================
use inventario_rrhh_prueba;

select id_usuario into @u from usuarios where usuario = 'dev_v42';
select id_persona into @p from personal_atencion where nombre_completo = 'Persona v42';

-- P01 ESPERADO: OK. Visita completa, emision de carnet, kardex y stock en una sola llamada.
set @lineas = json_array(
    json_object(
        'id_material', 'CARNET-V42',
        'tipo_movimiento', 'ENTREGA',
        'cantidad', 1,
        'codigo_carnet', 'CARNET-V42-010',
        'id_persona_impresion', @p
    )
);
call sp_registrar_visita(
    @u, @p, '11045', '029', 'Maria', null, 'Procedimiento', null,
    'RRHH', null, @lineas, @visita_procedimiento
);
select @visita_procedimiento as visita_creada;

-- P02 ESPERADO: ERROR 1062. Una segunda visita con el mismo codigo revierte completa.
set @lineas_repetidas = json_array(
    json_object(
        'id_material', 'CARNET-V42',
        'tipo_movimiento', 'ENTREGA',
        'cantidad', 1,
        'codigo_carnet', 'CARNET-V42-010',
        'id_persona_impresion', @p
    )
);
call sp_registrar_visita(
    @u, @p, '11046', '029', 'Error', null, 'Repetido', null,
    'RRHH', null, @lineas_repetidas, @visita_repetida
);
select count(*) as visitas_repetidas from visitas where empleado_id = '11046';

-- P03 ESPERADO: OK. La merma descuenta una unidad y guarda su codigo.
call sp_registrar_merma(@u, @p, 'CARNET-V42', 1, 'CARNET-V42-011', 'Impresion fallida', @merma_procedimiento);
select @merma_procedimiento as merma_creada;

-- P04 ESPERADO: OK. El comprobante se adjunta a la visita creada.
call sp_adjuntar_comprobante(
    @visita_procedimiento, 'prueba-v42.jpg', 'image/jpeg', 3, repeat('a', 64), 0xFFD8FF,
    @u, @p, @documento_procedimiento
);
select @documento_procedimiento as documento_creado;

-- P05 ESPERADO: una visita para Maria y CARNET-V42 = 6. No debe haber diferencias.
call sp_buscar_visitas(curdate() - interval 1 day, curdate(), 'Maria');
select id_material, cantidad_material from materiales where id_material = 'CARNET-V42';
select * from v_control_stock where diferencia <> 0;
