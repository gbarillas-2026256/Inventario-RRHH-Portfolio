-- ============================================================
-- pruebas_usuarios_v4_8.sql
-- Requiere el bootstrap v4.8 y las pruebas previas.
-- A02/A03 muestran un usuario nuevo y sus credenciales; A04/A05
-- prueban cambio de clave y desactivacion sin exponer hashes.
-- ============================================================
use inventario_rrhh_prueba;

select u.id_usuario, u.id_persona
  into @u_admin_v48, @p_admin_v48
  from usuarios u
 where u.usuario = 'admin_v48';

-- Hashes ficticios con formato BCrypt valido. No son credenciales reales.
set @prefijo_bcrypt_v48 := concat(char(36), '2a', char(36), '12', char(36));
set @hash_nuevo_v48 := concat(@prefijo_bcrypt_v48, repeat('A', 53));

-- A02 ESPERADO: crea operador y persona ligada.
call sp_crear_usuario(
    @u_admin_v48, @p_admin_v48, 'Operador prueba v48', 'operador_v48',
    @hash_nuevo_v48, 'OPERADOR', @u_operador_v48
);

-- A03 ESPERADO: una fila con credenciales del operador, nunca de carga_inicial.
call sp_obtener_credenciales('operador_v48');

-- A04 ESPERADO: OK, el hash cambia y solo se muestra un indicador booleano.
set @prefijo_bcrypt_b_v48 := concat(char(36), '2b', char(36), '12', char(36));
set @hash_cambiado_v48 := concat(@prefijo_bcrypt_b_v48, repeat('B', 53));
call sp_cambiar_clave(@u_admin_v48, @p_admin_v48, @u_operador_v48, @hash_cambiado_v48);
select password_hash = @hash_cambiado_v48 as clave_actualizada
  from usuarios
 where id_usuario = @u_operador_v48;

-- A04b ESPERADO: ERROR 1644. Un OPERADOR no puede cambiar la clave de otro usuario.
select id_persona into @p_operador_v48 from usuarios where id_usuario = @u_operador_v48;
set @hash_bloqueado_v48 := concat(@prefijo_bcrypt_b_v48, repeat('C', 53));
call sp_cambiar_clave(@u_operador_v48, @p_operador_v48, @u_admin_v48, @hash_bloqueado_v48);
select password_hash <> @hash_bloqueado_v48 as clave_admin_intacta
  from usuarios
 where id_usuario = @u_admin_v48;

-- A05 ESPERADO: inactivo y login sin filas.
call sp_cambiar_estado_usuario(@u_admin_v48, @p_admin_v48, @u_operador_v48, false);
call sp_obtener_credenciales('operador_v48');

-- A06 ESPERADO: ERROR 1644 por usuario repetido; solo existe un operador_v48.
call sp_crear_usuario(
    @u_admin_v48, @p_admin_v48, 'Operador repetido v48', 'operador_v48',
    @hash_nuevo_v48, 'OPERADOR', @u_repetido_v48
);
select count(*) as usuarios_operador_v48
  from usuarios
 where usuario = 'operador_v48';

-- A07 ESPERADO: ERROR 1644; no se puede crear un segundo administrador inicial.
call sp_crear_primer_administrador('Otro administrador', 'otro_admin_v48', @hash_nuevo_v48, @u_otro_admin_v48);

-- A08 ESPERADO: lista administrativa sin password_hash y stock integro.
call sp_listar_usuarios(@u_admin_v48, @p_admin_v48);
select * from v_control_stock where diferencia <> 0;

-- A09 ESPERADO: ERROR 1644. BCrypt con costo menor que 12 no se admite.
set @prefijo_bcrypt_debil_v49 := concat(char(36), '2a', char(36), '10', char(36));
set @hash_debil_v49 := concat(@prefijo_bcrypt_debil_v49, repeat('D', 53));
call sp_crear_usuario(
    @u_admin_v48, @p_admin_v48, 'Hash debil prueba v49', 'hash_debil_v49',
    @hash_debil_v49, 'OPERADOR', @u_hash_debil_v49
);
select count(*) as usuarios_hash_debil_v49
  from usuarios
 where usuario = 'hash_debil_v49';
