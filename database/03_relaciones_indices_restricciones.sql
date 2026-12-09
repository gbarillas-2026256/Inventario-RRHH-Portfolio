-- ============================================================
-- 03_relaciones_indices_restricciones.sql  (v4.3)
-- Llaves foraneas, CHECK e indices. Todas las FK son RESTRICT (por defecto):
-- nada con historial se puede borrar.
-- Nota CHECK: MySQL acepta la fila cuando la condicion da NULL, no solo TRUE.
-- Por eso las condiciones con columnas NULL usan coalesce/ifnull.
-- Los CHECK solo ven la fila que se inserta; lo que cruza tablas lo vigilan los triggers de 04.
-- Requiere 02_tablas.sql.
-- ============================================================

use inventario_recursos_humanos_in4av;

alter table usuarios
    add constraint ck_usuarios_rol     check (rol in ('OPERADOR', 'ENCARGADO', 'DESARROLLADOR')),
    add constraint ck_usuarios_usuario check (char_length(trim(usuario)) > 0),
    add constraint fk_usuarios_persona foreign key (id_persona) references personal_atencion (id_persona);   -- [F1]

alter table personal_atencion                                                          -- [M5]
    add constraint ck_personal_atencion_nombre check (char_length(trim(nombre_completo)) > 0);

alter table materiales
    add constraint ck_materiales_id     check (id_material regexp '^[A-Za-z0-9-]+$'),   -- solo letras, numeros y guiones
    add constraint ck_materiales_nombre check (char_length(trim(nombre_material)) > 0),
    add constraint ck_materiales_precio check (precio_material is null or precio_material >= 0);

alter table visitas
    add constraint fk_visitas_usuario foreign key (id_usuario) references usuarios (id_usuario),
    add constraint fk_visitas_persona foreign key (id_persona) references personal_atencion (id_persona),
    add constraint ck_visitas_texto   check (char_length(trim(empleado_id)) > 0
                                         and char_length(trim(nombre_1)) > 0
                                         and char_length(trim(apellido_1)) > 0
                                         and char_length(trim(ubicacion_fisica)) > 0),
    add constraint ck_visitas_uuid    check (uuid_operacion is null or uuid_operacion regexp
        '^[0-9A-Fa-f]{8}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{12}$'),
    add index idx_visitas_empleado (empleado_id, fecha_visita),   -- busqueda por ID y "ultima visita de ese ID"
    add index idx_visitas_nombre   (apellido_1, nombre_1),        -- busqueda por nombre y apellidos
    add index idx_visitas_fecha    (fecha_visita);

alter table detalle_visita
    add constraint fk_detalle_visita_visita   foreign key (id_visita)         references visitas (id_visita),
    add constraint fk_detalle_visita_material foreign key (id_material)       references materiales (id_material),
    add constraint fk_detalle_visita_origen   foreign key (id_detalle_origen) references detalle_visita (id_detalle),   -- [M2]
    add constraint ck_detalle_visita_tipo     check (tipo_movimiento in ('ENTREGA', 'EXTRAVIO', 'DEVOLUCION_EMPLEADO')),
    add constraint ck_detalle_visita_cantidad check (cantidad > 0),
    -- EXTRAVIO exige numero de denuncia; el resto de tipos no puede traerlo
    add constraint ck_detalle_visita_denuncia check (
           (tipo_movimiento = 'EXTRAVIO'  and coalesce(char_length(trim(numero_denuncia)), 0) > 0)
        or (tipo_movimiento <> 'EXTRAVIO' and numero_denuncia is null)),
    -- [M2] solo una DEVOLUCION_EMPLEADO puede apuntar a una entrega de origen
    add constraint ck_detalle_visita_origen   check (tipo_movimiento = 'DEVOLUCION_EMPLEADO' or id_detalle_origen is null);

alter table visita_documento                                                           -- [F2]
    add constraint fk_visita_documento_visita  foreign key (id_visita)  references visitas (id_visita),
    add constraint fk_visita_documento_usuario foreign key (id_usuario) references usuarios (id_usuario),
    add constraint fk_visita_documento_persona foreign key (id_persona) references personal_atencion (id_persona),
    add constraint ck_visita_documento_nombre  check (char_length(trim(nombre_archivo)) > 0),
    add constraint ck_visita_documento_mime    check (tipo_mime in ('image/jpeg', 'image/png')),
    add constraint ck_visita_documento_tamano  check (tamano_bytes between 1 and 2097152),            -- maximo 2 MB
    add constraint ck_visita_documento_real    check (octet_length(imagen) = tamano_bytes),
    add constraint ck_visita_documento_hash    check (hash_sha256 regexp '^[0-9a-f]{64}$'),
    -- los primeros bytes deben ser los de un PNG o un JPEG de verdad (descarta archivos que solo cambian la extension)
    add constraint ck_visita_documento_formato check (
           (tipo_mime = 'image/png'  and left(imagen, 8) = 0x89504E470D0A1A0A)
        or (tipo_mime = 'image/jpeg' and left(imagen, 3) = 0xFFD8FF)),
    add index idx_visita_documento_visita (id_visita, id_documento);

alter table solicitudes_compra
    add constraint fk_solicitudes_compra_usuario foreign key (id_usuario) references usuarios (id_usuario),
    add constraint fk_solicitudes_compra_persona foreign key (id_persona) references personal_atencion (id_persona),
    add constraint ck_solicitudes_compra_estado  check (estado in ('SOLICITADA', 'RECIBIDA_PARCIAL', 'RECIBIDA', 'CANCELADA')),
    add constraint ck_solicitudes_compra_texto   check (char_length(trim(solicitado_a)) > 0),
    add index idx_solicitudes_compra_fecha (fecha_solicitud);

alter table detalle_solicitud_compra
    add constraint fk_detalle_solicitud_compra_solic    foreign key (id_solicitud_compra) references solicitudes_compra (id_solicitud_compra),
    add constraint fk_detalle_solicitud_compra_material foreign key (id_material)         references materiales (id_material),
    add constraint ck_detalle_solicitud_compra_cant     check (cantidad_solicitada > 0);

alter table ingresos
    add constraint fk_ingresos_solicitud foreign key (id_solicitud_compra) references solicitudes_compra (id_solicitud_compra),
    add constraint fk_ingresos_usuario   foreign key (id_usuario)          references usuarios (id_usuario),
    add constraint fk_ingresos_persona   foreign key (id_persona)          references personal_atencion (id_persona),
    add index idx_ingresos_fecha (fecha_ingreso);

alter table detalle_ingreso
    add constraint fk_detalle_ingreso_ingreso  foreign key (id_ingreso)  references ingresos (id_ingreso),
    add constraint fk_detalle_ingreso_material foreign key (id_material) references materiales (id_material),
    add constraint ck_detalle_ingreso_cantidad check (cantidad > 0),
    add constraint ck_detalle_ingreso_estado   check (estado_material in ('BUEN_ESTADO', 'MAL_ESTADO', 'NO_ES_LO_SOLICITADO'));

alter table devoluciones_proveedor
    add constraint fk_devoluciones_proveedor_usuario foreign key (id_usuario)         references usuarios (id_usuario),
    add constraint fk_devoluciones_proveedor_persona foreign key (id_persona)         references personal_atencion (id_persona),
    add constraint fk_devoluciones_proveedor_ingreso foreign key (id_detalle_ingreso) references detalle_ingreso (id_detalle_ingreso),   -- [M1]
    add constraint ck_devoluciones_proveedor_cant    check (cantidad > 0),
    add constraint ck_devoluciones_proveedor_texto   check (char_length(trim(proveedor)) > 0
                                                        and char_length(trim(motivo)) > 0),
    add index idx_devoluciones_proveedor_fecha   (fecha_devolucion),
    add index idx_devoluciones_proveedor_ingreso (id_detalle_ingreso);

alter table kardex
    add constraint fk_kardex_material        foreign key (id_material)        references materiales (id_material),
    add constraint fk_kardex_usuario         foreign key (id_usuario)         references usuarios (id_usuario),
    add constraint fk_kardex_persona         foreign key (id_persona)         references personal_atencion (id_persona),
    add constraint fk_kardex_detalle_visita  foreign key (id_detalle_visita)  references detalle_visita (id_detalle),
    add constraint fk_kardex_detalle_ingreso foreign key (id_detalle_ingreso) references detalle_ingreso (id_detalle_ingreso),
    add constraint fk_kardex_devolucion      foreign key (id_devolucion)      references devoluciones_proveedor (id_devolucion),
    add constraint ck_kardex_tipo     check (tipo_movimiento in
        ('ENTREGA', 'EXTRAVIO', 'DEVOLUCION_EMPLEADO', 'INGRESO', 'DEVOLUCION_PROVEEDOR', 'AJUSTE')),
    add constraint ck_kardex_cantidad check (cantidad_movimiento <> 0),
    add constraint ck_kardex_saldo    check (cast(stock_anterior as signed) + cantidad_movimiento = cast(stock_posterior as signed)),
    -- el signo debe corresponder al tipo (AJUSTE puede ser + o -)
    add constraint ck_kardex_signo    check (
           (tipo_movimiento in ('ENTREGA', 'EXTRAVIO', 'DEVOLUCION_PROVEEDOR') and cantidad_movimiento < 0)
        or (tipo_movimiento in ('INGRESO', 'DEVOLUCION_EMPLEADO')              and cantidad_movimiento > 0)
        or  tipo_movimiento = 'AJUSTE'),
    -- el tipo debe corresponder al origen: exactamente uno, ninguno si es AJUSTE
    add constraint ck_kardex_origen   check (
           (tipo_movimiento in ('ENTREGA', 'EXTRAVIO', 'DEVOLUCION_EMPLEADO')
                and id_detalle_visita is not null and id_detalle_ingreso is null     and id_devolucion is null)
        or (tipo_movimiento = 'INGRESO'
                and id_detalle_ingreso is not null and id_detalle_visita is null     and id_devolucion is null)
        or (tipo_movimiento = 'DEVOLUCION_PROVEEDOR'
                and id_devolucion is not null      and id_detalle_visita is null     and id_detalle_ingreso is null)
        or (tipo_movimiento = 'AJUSTE'
                and id_detalle_visita is null and id_detalle_ingreso is null and id_devolucion is null)),
    add constraint ck_kardex_ajuste   check (tipo_movimiento <> 'AJUSTE' or coalesce(char_length(trim(motivo)), 0) > 0),
    add index idx_kardex_material_fecha (id_material, fecha_movimiento),
    add index idx_kardex_fecha          (fecha_movimiento);

alter table reportes
    add constraint fk_reportes_emisor  foreign key (id_emisor) references usuarios (id_usuario),
    add constraint ck_reportes_tipo    check (tipo_reporte in ('DIARIO', 'MENSUAL', 'FALLA', 'FALTA', 'OTRO')),
    add constraint ck_reportes_estado  check (estado in ('PENDIENTE', 'OBSERVADO', 'APROBADO')),
    add constraint ck_reportes_periodo check (periodo_inicio is null or periodo_fin is null or periodo_fin >= periodo_inicio),
    -- [M7] los reportes DIARIO y MENSUAL siempre traen su periodo; el diario es de un solo dia
    add constraint ck_reportes_periodo_obligatorio check (
           tipo_reporte not in ('DIARIO', 'MENSUAL') or (periodo_inicio is not null and periodo_fin is not null)),
    add constraint ck_reportes_diario  check (tipo_reporte <> 'DIARIO' or periodo_inicio = periodo_fin),
    add index idx_reportes_estado (estado, fecha_envio);

alter table historial_reporte
    add constraint fk_historial_reporte_reporte foreign key (id_reporte) references reportes (id_reporte),
    add constraint fk_historial_reporte_usuario foreign key (id_usuario) references usuarios (id_usuario),
    -- unicas transiciones validas; ifnull evita que NULL deje pasar una transicion invalida
    add constraint ck_historial_reporte_transicion check (
           (estado_anterior is null                  and estado_nuevo = 'PENDIENTE')
        or (ifnull(estado_anterior, '') = 'PENDIENTE' and estado_nuevo in ('OBSERVADO', 'APROBADO'))
        or (ifnull(estado_anterior, '') = 'OBSERVADO' and estado_nuevo = 'PENDIENTE')),
    add constraint ck_historial_reporte_observacion check (
           estado_nuevo <> 'OBSERVADO' or coalesce(char_length(trim(comentario)), 0) > 0),
    add index idx_historial_reporte_reporte (id_reporte, fecha_cambio);

alter table bienes
    add constraint ck_bienes_valor check (valor >= 0),
    add index idx_bienes_denominacion (denominacion),
    add index idx_bienes_serie        (no_serie);

alter table verificaciones_bien
    add constraint fk_verificaciones_bien_bien    foreign key (no_bien)    references bienes (no_bien),
    add constraint fk_verificaciones_bien_usuario foreign key (id_usuario) references usuarios (id_usuario),
    add constraint fk_verificaciones_bien_persona foreign key (id_persona) references personal_atencion (id_persona),
    add constraint fk_verificaciones_bien_reporte foreign key (id_reporte) references reportes (id_reporte),
    add constraint ck_verificaciones_bien_verif   check (verificacion in ('ENCONTRADO', 'FALTANTE')),
    add constraint ck_verificaciones_bien_estado  check (estado_fisico is null
        or estado_fisico in ('EN_CAJA', 'BUEN_ESTADO', 'REGULAR', 'MAL_ESTADO')),
    -- ENCONTRADO <-> trae estado fisico;  FALTANTE <-> trae el reporte que lo informa
    -- (que ese reporte sea de tipo FALTA lo vigila el trigger de 04)
    add constraint ck_verificaciones_bien_coher   check ((verificacion = 'ENCONTRADO') = (estado_fisico is not null)),
    add constraint ck_verificaciones_bien_reporte check ((verificacion = 'FALTANTE')  = (id_reporte is not null)),
    add index idx_verificaciones_bien_bien  (no_bien, id_verificacion),
    add index idx_verificaciones_bien_fecha (fecha_verificacion);

-- Verificacion rapida: deben ser 16 tablas (15 de la v4 + visita_documento).
-- Las vistas se crean en 05_vistas.sql.
select table_type, count(*) as cantidad
  from information_schema.tables
 where table_schema = 'inventario_recursos_humanos_in4av'
 group by table_type;
