-- ============================================================
-- v4_2_carnets_livianos_y_mermas.sql
-- Actualiza una base v4.1 a v4.2 sin borrar filas.
-- Requiere que la base activa sea inventario_recursos_humanos_in4av
-- (o inventario_rrhh_prueba al validar la migracion).
-- Ejecutar UNA vez. Si se repite, fallara porque las columnas, tablas
-- y restricciones ya existen; eso no modifica datos.
-- ============================================================

-- El renglon se conserva en cada visita. Es NULL para visitas anteriores
-- y obligatorio para las nuevas que registre el procedimiento.
alter table visitas
    add column renglon char(3) null after empleado_id,
    add constraint ck_visitas_renglon check (renglon is null or renglon regexp '^[0-9]{3}$');

-- Marca el material que representa carnets en blanco. No hay catalogo previo
-- de codigos: el codigo se registra al entregar el carnet.
alter table materiales
    add column es_carnet boolean not null default false after activo;

-- Un codigo emitido corresponde a una sola linea de ENTREGA de un material
-- marcado como carnet. El trigger comprueba esa relacion.
create table carnet_emitido (
    id_carnet          int unsigned not null auto_increment,
    id_detalle_entrega int unsigned not null,
    codigo_carnet      varchar(60)  not null,
    fecha_emision      datetime     not null default current_timestamp,
    id_usuario         int unsigned not null,
    id_persona         int unsigned not null,
    constraint pk_carnet_emitido                 primary key (id_carnet),
    constraint uq_carnet_emitido_detalle_entrega unique (id_detalle_entrega),
    constraint uq_carnet_emitido_codigo          unique (codigo_carnet)
);

alter table carnet_emitido
    add constraint fk_carnet_emitido_detalle foreign key (id_detalle_entrega) references detalle_visita (id_detalle),
    add constraint fk_carnet_emitido_usuario foreign key (id_usuario)         references usuarios (id_usuario),
    add constraint fk_carnet_emitido_persona foreign key (id_persona)         references personal_atencion (id_persona),
    add constraint ck_carnet_emitido_codigo  check (char_length(trim(codigo_carnet)) > 0),
    add index idx_carnet_emitido_fecha (fecha_emision),
    add index idx_carnet_emitido_persona (id_persona, fecha_emision);

-- MERMA registra una impresion fallida, dano u otra perdida operativa.
-- codigo_carnet queda NULL si el carnet se dano antes de que existiera codigo.
create table mermas (
    id_merma       int unsigned not null auto_increment,
    fecha_merma    datetime     not null default current_timestamp,
    id_material    varchar(30)  not null,
    cantidad       int unsigned not null,
    codigo_carnet  varchar(60)  null,
    motivo         varchar(255) not null,
    id_usuario     int unsigned not null,
    id_persona     int unsigned not null,
    constraint pk_mermas                primary key (id_merma),
    constraint uq_mermas_codigo_carnet  unique (codigo_carnet)
);

alter table mermas
    add constraint fk_mermas_material foreign key (id_material) references materiales (id_material),
    add constraint fk_mermas_usuario  foreign key (id_usuario)  references usuarios (id_usuario),
    add constraint fk_mermas_persona  foreign key (id_persona)  references personal_atencion (id_persona),
    add constraint ck_mermas_cantidad check (cantidad > 0),
    add constraint ck_mermas_motivo   check (char_length(trim(motivo)) > 0),
    add constraint ck_mermas_codigo   check (codigo_carnet is null or char_length(trim(codigo_carnet)) > 0),
    add index idx_mermas_fecha (fecha_merma),
    add index idx_mermas_material (id_material, fecha_merma);

-- Una merma es un cuarto origen valido del kardex. Estos DROP CHECK solo
-- sustituyen reglas de validacion; no eliminan registros ni cambian saldos.
alter table kardex
    add column id_merma int unsigned null after id_devolucion,
    add constraint uq_kardex_merma unique (id_merma),
    add constraint fk_kardex_merma foreign key (id_merma) references mermas (id_merma),
    drop check ck_kardex_tipo,
    drop check ck_kardex_signo,
    drop check ck_kardex_origen,
    add constraint ck_kardex_tipo check (tipo_movimiento in
        ('ENTREGA', 'EXTRAVIO', 'DEVOLUCION_EMPLEADO', 'INGRESO', 'DEVOLUCION_PROVEEDOR', 'AJUSTE', 'MERMA')),
    add constraint ck_kardex_signo check (
           (tipo_movimiento in ('ENTREGA', 'EXTRAVIO', 'DEVOLUCION_PROVEEDOR', 'MERMA') and cantidad_movimiento < 0)
        or (tipo_movimiento in ('INGRESO', 'DEVOLUCION_EMPLEADO')                       and cantidad_movimiento > 0)
        or  tipo_movimiento = 'AJUSTE'),
    add constraint ck_kardex_origen check (
           (tipo_movimiento in ('ENTREGA', 'EXTRAVIO', 'DEVOLUCION_EMPLEADO')
                and id_detalle_visita is not null and id_detalle_ingreso is null and id_devolucion is null and id_merma is null)
        or (tipo_movimiento = 'INGRESO'
                and id_detalle_ingreso is not null and id_detalle_visita is null and id_devolucion is null and id_merma is null)
        or (tipo_movimiento = 'DEVOLUCION_PROVEEDOR'
                and id_devolucion is not null and id_detalle_visita is null and id_detalle_ingreso is null and id_merma is null)
        or (tipo_movimiento = 'MERMA'
                and id_merma is not null and id_detalle_visita is null and id_detalle_ingreso is null and id_devolucion is null)
        or (tipo_movimiento = 'AJUSTE'
                and id_detalle_visita is null and id_detalle_ingreso is null and id_devolucion is null and id_merma is null));

delimiter $$

-- La emision solo puede nacer de una entrega unitaria de un material-carnet.
create trigger trg_carnet_emitido_bi before insert on carnet_emitido for each row
begin
    declare v_tipo varchar(20);
    declare v_cantidad int unsigned;
    declare v_es_carnet boolean;
    declare v_repetido int default 0;

    select d.tipo_movimiento, d.cantidad, m.es_carnet
      into v_tipo, v_cantidad, v_es_carnet
      from detalle_visita d
      join materiales m on m.id_material = d.id_material
     where d.id_detalle = new.id_detalle_entrega;

    if v_tipo is null or v_tipo <> 'ENTREGA' or v_cantidad <> 1 or v_es_carnet <> true then
        signal sqlstate '45000' set message_text = 'Un carnet emitido requiere una entrega unitaria de un material marcado como carnet';
    end if;

    select count(*) into v_repetido from mermas where codigo_carnet = new.codigo_carnet;
    if v_repetido > 0 then
        signal sqlstate '45000' set message_text = 'El codigo del carnet ya fue registrado como merma';
    end if;
end$$

create trigger trg_carnet_emitido_bu before update on carnet_emitido for each row
    signal sqlstate '45000' set message_text = 'carnet_emitido es inmutable: una correccion se registra como nueva operacion';
create trigger trg_carnet_emitido_bd before delete on carnet_emitido for each row
    signal sqlstate '45000' set message_text = 'carnet_emitido es inmutable: una correccion se registra como nueva operacion';

-- Si se escribe un codigo de carnet en una merma, debe ser una sola unidad de
-- un material marcado como carnet y no puede ser un codigo ya emitido.
create trigger trg_mermas_bi before insert on mermas for each row
begin
    declare v_es_carnet boolean;
    declare v_repetido int default 0;

    select es_carnet into v_es_carnet from materiales where id_material = new.id_material;

    if new.codigo_carnet is not null then
        if v_es_carnet <> true or new.cantidad <> 1 then
            signal sqlstate '45000' set message_text = 'Un codigo de carnet en merma requiere una unidad de un material marcado como carnet';
        end if;
        select count(*) into v_repetido from carnet_emitido where codigo_carnet = new.codigo_carnet;
        if v_repetido > 0 then
            signal sqlstate '45000' set message_text = 'El codigo del carnet ya fue emitido y no puede registrarse como merma';
        end if;
    end if;
end$$

create trigger trg_mermas_bu before update on mermas for each row
    signal sqlstate '45000' set message_text = 'mermas es inmutable: una correccion se registra como AJUSTE autorizado';
create trigger trg_mermas_bd before delete on mermas for each row
    signal sqlstate '45000' set message_text = 'mermas es inmutable: una correccion se registra como AJUSTE autorizado';

-- La fila MERMA del kardex debe coincidir con su registro de merma.
create trigger trg_kardex_merma_bi before insert on kardex for each row
begin
    declare v_material varchar(30);
    declare v_cantidad int unsigned;

    if new.tipo_movimiento = 'MERMA' then
        select id_material, cantidad into v_material, v_cantidad
          from mermas
         where id_merma = new.id_merma;

        if v_material is null or v_material <> new.id_material or v_cantidad <> abs(new.cantidad_movimiento) then
            signal sqlstate '45000' set message_text = 'kardex: la merma no coincide con el material o la cantidad registrados';
        end if;
    end if;
end$$

delimiter ;

-- La sugerencia de la ultima visita tambien conserva el renglon.
create or replace view v_ultima_visita_empleado as
select v.empleado_id, v.renglon, v.nombre_1, v.nombre_2, v.apellido_1, v.apellido_2,
       v.ubicacion_fisica, v.telefono, v.fecha_visita, v.id_visita
  from visitas v
 where v.id_visita = (select max(v2.id_visita) from visitas v2 where v2.empleado_id = v.empleado_id);

-- Verificacion esperada: 18 tablas, 30 triggers y 4 vistas.
select (select count(*) from information_schema.tables where table_schema = database() and table_type = 'BASE TABLE') as tablas,
       (select count(*) from information_schema.triggers where trigger_schema = database()) as triggers,
       (select count(*) from information_schema.views where table_schema = database()) as vistas;
