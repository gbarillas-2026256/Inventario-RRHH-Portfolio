-- ============================================================
-- pruebas_catalogo_y_carnets_v4_9.sql
-- Prueba catalogo administrable, cuenta individual y la persona
-- impresora obligatoria y distinta de quien atendio.
-- ============================================================
use inventario_rrhh_prueba;

select id_usuario, id_persona
  into @u_admin_v49, @p_admin_v49
  from usuarios
 where usuario = 'admin_v48';
select id_usuario, id_persona
  into @u_operacion_v49, @p_atendio_v49
  from usuarios
 where usuario = 'operadora.actualizada';

-- C01 ESPERADO: ENCARGADO/DESARROLLADOR crea y corrige el catalogo.
call sp_crear_personal_atencion(@u_admin_v49, @p_admin_v49, 'Imprime prueba v49', @p_imprime_v49);
call sp_actualizar_personal_atencion(
    @u_admin_v49, @p_admin_v49, @p_imprime_v49, 'Imprime carnet prueba v49'
);
call sp_listar_personal_turno();

-- C02 ESPERADO: cuenta individual registra una visita; otra persona imprime el carnet.
set @lineas_v49 := json_array(
    json_object(
        'id_material', 'CARNET-V42',
        'tipo_movimiento', 'ENTREGA',
        'cantidad', 1,
        'codigo_carnet', 'CARNET-V49-001',
        'id_persona_impresion', @p_imprime_v49
    ),
    json_object(
        'id_material', 'CARNET-V42',
        'tipo_movimiento', 'ENTREGA',
        'cantidad', 1,
        'codigo_carnet', 'CARNET-V49-002',
        'id_persona_impresion', @p_atendio_v49
    )
);
call sp_registrar_visita(
    @u_operacion_v49, @p_atendio_v49, '11048', '029', 'Rosa', null, 'Catalogo', null,
    'RRHH', null, @lineas_v49, @visita_v49
);
select v.id_visita, pa.nombre_completo as atendio, pi.nombre_completo as imprimio, ce.codigo_carnet
  from visitas v
  join personal_atencion pa on pa.id_persona = v.id_persona
  join detalle_visita dv on dv.id_visita = v.id_visita
  join carnet_emitido ce on ce.id_detalle_entrega = dv.id_detalle
  join personal_atencion pi on pi.id_persona = ce.id_persona_impresion
 where v.id_visita = @visita_v49;
select count(*) as carnets_emitidos_v49,
       count(distinct ce.id_persona_impresion) as impresoras_distintas_v49
  from carnet_emitido ce
  join detalle_visita dv on dv.id_detalle = ce.id_detalle_entrega
 where dv.id_visita = @visita_v49;

-- C03 ESPERADO: ERROR 1644 y ninguna visita cuando falta quien imprimio.
set @lineas_sin_impresora_v49 := json_array(
    json_object(
        'id_material', 'CARNET-V42',
        'tipo_movimiento', 'ENTREGA',
        'cantidad', 1,
        'codigo_carnet', 'CARNET-V49-003'
    )
);
call sp_registrar_visita(
    @u_operacion_v49, @p_atendio_v49, '11049', '029', 'Error', null, 'Sin impresora', null,
    'RRHH', null, @lineas_sin_impresora_v49, @visita_sin_impresora_v49
);
select count(*) as visitas_sin_impresora_v49
  from visitas
 where empleado_id = '11049';

-- C04 ESPERADO: al desactivar, desaparece de turnos nuevos pero conserva historial.
call sp_cambiar_estado_personal_atencion(@u_admin_v49, @p_admin_v49, @p_imprime_v49, false);
select count(*) as impresoras_activas_v49
  from personal_atencion
 where id_persona = @p_imprime_v49 and activo = true;
call sp_listar_personal_turno();
select * from v_control_stock where diferencia <> 0;

-- C05 ESPERADO: ERROR 1644. Una persona inactiva no puede imprimir otro carnet.
set @lineas_impresora_inactiva_v49 := json_array(
    json_object(
        'id_material', 'CARNET-V42',
        'tipo_movimiento', 'ENTREGA',
        'cantidad', 1,
        'codigo_carnet', 'CARNET-V49-004',
        'id_persona_impresion', @p_imprime_v49
    )
);
call sp_registrar_visita(
    @u_operacion_v49, @p_atendio_v49, '11050', '029', 'Error', null, 'Impresora inactiva', null,
    'RRHH', null, @lineas_impresora_inactiva_v49, @visita_impresora_inactiva_v49
);
select count(*) as visitas_impresora_inactiva_v49
  from visitas
 where empleado_id = '11050';
select * from v_control_stock where diferencia <> 0;
