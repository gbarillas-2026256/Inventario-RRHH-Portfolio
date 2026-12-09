-- ============================================================
-- pruebas_usuarios_v5.sql
-- Cuenta individual obligatoria, actualizacion administrativa y
-- rechazo de una visita que suplanta a otra persona.
-- Requiere la regresion previa y procedimientos v5 instalados.
-- ============================================================
use inventario_rrhh_prueba;

select u.id_usuario, u.id_persona
  into @u_admin_v5, @p_admin_v5
  from usuarios u
 where u.usuario = 'admin_v48';

-- Hash ficticio con formato BCrypt valido. No es una credencial real.
set @prefijo_bcrypt_v5 := concat(char(36), '2a', char(36), '12', char(36));
set @hash_usuario_v5 := concat(@prefijo_bcrypt_v5, repeat('E', 53));

-- U01 ESPERADO: crea una OPERADOR individual ligada a una persona.
call sp_crear_usuario(
    @u_admin_v5, @p_admin_v5, 'Operadora prueba v5', 'operadora.v5',
    @hash_usuario_v5, 'OPERADOR', @u_operadora_v5
);
select usuario, id_persona is not null as cuenta_individual
  from usuarios
 where id_usuario = @u_operadora_v5;

-- U02 ESPERADO: ENCARGADO/DESARROLLADOR puede corregir usuario y rol.
call sp_actualizar_usuario(
    @u_admin_v5, @p_admin_v5, @u_operadora_v5, 'operadora.actualizada', 'OPERADOR'
);
call sp_obtener_credenciales('operadora.actualizada');

-- U03 ESPERADO: ERROR 1644. Ya no se permiten cuentas compartidas sin persona.
call sp_crear_usuario(
    @u_admin_v5, @p_admin_v5, null, 'operacion_compartida_v5',
    @hash_usuario_v5, 'OPERADOR', @u_compartida_v5
);
select count(*) as cuentas_compartidas_v5
  from usuarios
 where id_persona is null;

-- U04 ESPERADO: ERROR 1644 y cero visitas. La cuenta individual no puede
-- registrar una visita como atendida por otra persona.
set @lineas_suplantacion_v5 := json_array(
    json_object('id_material', 'MAT-001', 'tipo_movimiento', 'ENTREGA', 'cantidad', 1)
);
call sp_registrar_visita(
    @u_operadora_v5, @p_admin_v5, '11055', '011', 'Error', null, 'Suplantacion', null,
    'RRHH', null, @lineas_suplantacion_v5, @visita_suplantacion_v5
);
select count(*) as visitas_suplantacion_v5
  from visitas
 where empleado_id = '11055';

select column_name, is_nullable
  from information_schema.columns
 where table_schema = database()
   and table_name = 'usuarios'
   and column_name = 'id_persona';

-- U05 ESPERADO: cero. La migracion debe volver obligatoria la persona.
select count(*) as errores_v5_persona_obligatoria
  from information_schema.columns
 where table_schema = database()
   and table_name = 'usuarios'
   and column_name = 'id_persona'
   and is_nullable <> 'NO';
