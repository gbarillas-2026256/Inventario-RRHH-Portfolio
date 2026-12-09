-- ============================================================
-- pruebas_v4_1.sql
-- Pruebas de lo nuevo de la v4.1. SOLO para la base DESECHABLE inventario_rrhh_prueba, ya creada con los scripts 01 a 05
-- (v4.1) y despues de correr pruebas_integridad.sql (que no se modifica). Correr con: mysql --force
-- Cada prueba dice ESPERADO: OK, ERROR o lo que debe mostrar. Deben salir 8 errores.
-- ============================================================
use inventario_rrhh_prueba;

-- ---------- BASE ----------
insert into usuarios (usuario, password_hash, rol) values ('dev_v41', 'hash-de-prueba', 'DESARROLLADOR');
set @u := last_insert_id();
insert into personal_atencion (nombre_completo) values ('Persona A v41'), ('Persona B v41');
set @pa := last_insert_id();
set @pb := @pa + 1;

-- ---------- [F1] un usuario por persona ----------
-- F01 ESPERADO: OK (ligar el usuario a la Persona A)
update usuarios set id_persona = @pa where id_usuario = @u;
-- F02 ESPERADO: ERROR 1062 (la Persona A ya tiene usuario)
insert into usuarios (usuario, password_hash, rol, id_persona) values ('otro_v41', 'hash', 'OPERADOR', @pa);
-- F03 ESPERADO: ERROR 1452 (la persona 9999 no existe)
insert into usuarios (usuario, password_hash, rol, id_persona) values ('fantasma_v41', 'hash', 'OPERADOR', 9999);
-- F04 ESPERADO: OK (la Persona B puede tener el suyo)
insert into usuarios (usuario, password_hash, rol, id_persona) values ('operador_b_v41', 'hash', 'OPERADOR', @pb);

-- ---------- [F2] comprobante firmado ----------
insert into visitas (id_usuario, id_persona, empleado_id, nombre_1, apellido_1, ubicacion_fisica)
values (@u, @pa, '11012', 'Ana', 'Lopez', 'Departamento de prueba');
set @v1 := last_insert_id();
insert into visitas (id_usuario, id_persona, empleado_id, nombre_1, apellido_1, ubicacion_fisica)
values (@u, @pa, '11013', 'Luis', 'Perez', 'Departamento de prueba');
set @v2 := last_insert_id();

-- F05 ESPERADO: 2 filas (ninguna visita tiene comprobante todavia)
select id_visita, empleado_id from v_visitas_pendientes_firma where id_visita in (@v1, @v2);

-- F06 ESPERADO: OK (un PNG minimo: sus 8 bytes de cabecera, con tamano 8 y hash de 64 caracteres)
insert into visita_documento (id_visita, nombre_archivo, tipo_mime, tamano_bytes, hash_sha256, imagen, id_usuario, id_persona)
values (@v1, 'comprobante_v1.png', 'image/png', 8, repeat('a', 64), 0x89504E470D0A1A0A, @u, @pa);

-- F07 ESPERADO: 1 fila (solo queda pendiente la visita @v2)
select id_visita, empleado_id from v_visitas_pendientes_firma where id_visita in (@v1, @v2);

-- F08 ESPERADO: ERROR 3819 (tipo_mime application/pdf no permitido)
insert into visita_documento (id_visita, nombre_archivo, tipo_mime, tamano_bytes, hash_sha256, imagen, id_usuario, id_persona)
values (@v2, 'x.pdf', 'application/pdf', 8, repeat('b', 64), 0x89504E470D0A1A0A, @u, @pa);
-- F09 ESPERADO: ERROR 3819 (tamano declarado 9, real 8)
insert into visita_documento (id_visita, nombre_archivo, tipo_mime, tamano_bytes, hash_sha256, imagen, id_usuario, id_persona)
values (@v2, 'x.png', 'image/png', 9, repeat('c', 64), 0x89504E470D0A1A0A, @u, @pa);
-- F10 ESPERADO: ERROR 3819 (hash de solo 3 caracteres)
insert into visita_documento (id_visita, nombre_archivo, tipo_mime, tamano_bytes, hash_sha256, imagen, id_usuario, id_persona)
values (@v2, 'x.png', 'image/png', 8, 'abc', 0x89504E470D0A1A0A, @u, @pa);
-- F11 ESPERADO: ERROR 3819 (dice image/jpeg pero los bytes son de un PNG)
insert into visita_documento (id_visita, nombre_archivo, tipo_mime, tamano_bytes, hash_sha256, imagen, id_usuario, id_persona)
values (@v2, 'x.jpg', 'image/jpeg', 8, repeat('d', 64), 0x89504E470D0A1A0A, @u, @pa);

-- F12 ESPERADO: OK (un JPEG minimo: sus 3 bytes de cabecera; es una "correccion": segunda imagen de la visita @v1)
insert into visita_documento (id_visita, nombre_archivo, tipo_mime, tamano_bytes, hash_sha256, imagen, id_usuario, id_persona)
values (@v1, 'comprobante_v1_corregido.jpg', 'image/jpeg', 3, repeat('e', 64), 0xFFD8FF, @u, @pa);

-- ---------- Inmutabilidad ----------
-- F13 ESPERADO: ERROR 1644 (visita_documento es inmutable)
update visita_documento set nombre_archivo = 'cambiado.png' where id_visita = @v1;
-- F14 ESPERADO: ERROR 1644 (visita_documento es inmutable)
delete from visita_documento where id_visita = @v1;

-- ---------- Resumen ----------
-- F15 ESPERADO: 2 documentos para @v1 y 0 para @v2
select id_visita, count(*) as documentos from visita_documento group by id_visita;
-- F16 ESPERADO: tablas 16, triggers 23, vistas 4
select (select count(*) from information_schema.tables   where table_schema = 'inventario_rrhh_prueba' and table_type = 'BASE TABLE') as tablas,
       (select count(*) from information_schema.triggers where trigger_schema = 'inventario_rrhh_prueba')                              as triggers,
       (select count(*) from information_schema.views    where table_schema = 'inventario_rrhh_prueba')                              as vistas;
