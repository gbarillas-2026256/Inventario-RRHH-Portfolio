-- ============================================================
-- pruebas_primer_administrador_v4_8.sql
-- Se ejecuta antes de las demas pruebas: demuestra el unico
-- bootstrap posible en una base nueva.
-- ============================================================
use inventario_rrhh_prueba;

insert into personal_atencion (nombre_completo)
values ('Carga inicial de inventario');
set @p_inicial_v48 := last_insert_id();
insert into usuarios (usuario, password_hash, nombre_completo, id_persona, rol, activo)
values ('carga_inicial', '!sin-acceso-prueba-v48!', 'Carga inicial de inventario', @p_inicial_v48, 'DESARROLLADOR', true);

-- Hash ficticio con formato BCrypt valido para las validaciones del SP.
-- No corresponde a ninguna clave real ni se usa para iniciar sesion.
set @prefijo_bcrypt_v48 := concat(char(36), '2a', char(36), '12', char(36));
set @hash_v48 := concat(@prefijo_bcrypt_v48, repeat('A', 53));
call sp_crear_primer_administrador('Administrador prueba v48', 'admin_v48', @hash_v48, @u_admin_v48);

-- A01 ESPERADO: administrador activo y carga_inicial desactivado.
select usuario, rol, activo
  from usuarios
 where usuario in ('admin_v48', 'carga_inicial')
 order by usuario;
