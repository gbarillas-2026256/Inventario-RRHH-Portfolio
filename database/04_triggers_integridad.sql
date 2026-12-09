-- ============================================================
-- 04_triggers_integridad.sql  (v4.1)
-- Segunda barrera de integridad. NO son procedimientos de negocio (esos son la Entrega 3):
-- los triggers solo RECHAZAN lo que no debe existir; nunca insertan ni modifican datos.
--
--   [M3] Inmutabilidad: historial que no se puede editar ni borrar (UPDATE / DELETE rechazados). v4.1: incluye visita_documento.
--   [M1] Devolucion al proveedor: no puede devolver mas de lo que ingreso esa linea.
--   [M2] Devolucion del empleado: si indica su entrega de origen, debe cuadrar (mismo empleado,
--        mismo material, sin devolver mas de lo entregado).
--   [M4] Kardex: el saldo anterior debe ser el stock real y el origen debe coincidir con la linea que lo origina.
--   [M6] Verificacion FALTANTE: el reporte enlazado debe ser de tipo FALTA.
--   [M7] Reporte APROBADO no se modifica y el estado solo sigue transiciones validas.
--
-- Requiere 03_relaciones_indices_restricciones.sql.
-- Error de todos: SQLSTATE 45000 (en MySQL = codigo 1644) con mensaje en espanol; Java lo muestra tal cual.
-- ============================================================

use inventario_recursos_humanos_in4av;

-- ---------- [M3] INMUTABILIDAD (cuerpo de una sola sentencia: no necesita DELIMITER) ----------
create trigger trg_visitas_bu before update on visitas for each row
    signal sqlstate '45000' set message_text = 'visitas es inmutable: no se puede modificar una entrega registrada';
create trigger trg_visitas_bd before delete on visitas for each row
    signal sqlstate '45000' set message_text = 'visitas es inmutable: no se puede eliminar una entrega registrada';

create trigger trg_detalle_visita_bu before update on detalle_visita for each row
    signal sqlstate '45000' set message_text = 'detalle_visita es inmutable: no se puede modificar una linea registrada';
create trigger trg_detalle_visita_bd before delete on detalle_visita for each row
    signal sqlstate '45000' set message_text = 'detalle_visita es inmutable: no se puede eliminar una linea registrada';

create trigger trg_kardex_bu before update on kardex for each row
    signal sqlstate '45000' set message_text = 'kardex es inmutable: un error se corrige con un movimiento AJUSTE, no editando';
create trigger trg_kardex_bd before delete on kardex for each row
    signal sqlstate '45000' set message_text = 'kardex es inmutable: un error se corrige con un movimiento AJUSTE, no borrando';

create trigger trg_ingresos_bu before update on ingresos for each row
    signal sqlstate '45000' set message_text = 'ingresos es inmutable: no se puede modificar un ingreso registrado';
create trigger trg_ingresos_bd before delete on ingresos for each row
    signal sqlstate '45000' set message_text = 'ingresos es inmutable: no se puede eliminar un ingreso registrado';

create trigger trg_detalle_ingreso_bu before update on detalle_ingreso for each row
    signal sqlstate '45000' set message_text = 'detalle_ingreso es inmutable: no se puede modificar una linea registrada';
create trigger trg_detalle_ingreso_bd before delete on detalle_ingreso for each row
    signal sqlstate '45000' set message_text = 'detalle_ingreso es inmutable: no se puede eliminar una linea registrada';

create trigger trg_devoluciones_proveedor_bu before update on devoluciones_proveedor for each row
    signal sqlstate '45000' set message_text = 'devoluciones_proveedor es inmutable: no se puede modificar una devolucion registrada';
create trigger trg_devoluciones_proveedor_bd before delete on devoluciones_proveedor for each row
    signal sqlstate '45000' set message_text = 'devoluciones_proveedor es inmutable: no se puede eliminar una devolucion registrada';

create trigger trg_visita_documento_bu before update on visita_documento for each row
    signal sqlstate '45000' set message_text = 'visita_documento es inmutable: una firma equivocada se corrige subiendo otra imagen';
create trigger trg_visita_documento_bd before delete on visita_documento for each row
    signal sqlstate '45000' set message_text = 'visita_documento es inmutable: una firma equivocada se corrige subiendo otra imagen';

create trigger trg_historial_reporte_bu before update on historial_reporte for each row
    signal sqlstate '45000' set message_text = 'historial_reporte es inmutable: es la bitacora de revisiones';
create trigger trg_historial_reporte_bd before delete on historial_reporte for each row
    signal sqlstate '45000' set message_text = 'historial_reporte es inmutable: es la bitacora de revisiones';

create trigger trg_verificaciones_bien_bu before update on verificaciones_bien for each row
    signal sqlstate '45000' set message_text = 'verificaciones_bien es inmutable: una correccion es una verificacion nueva';
create trigger trg_verificaciones_bien_bd before delete on verificaciones_bien for each row
    signal sqlstate '45000' set message_text = 'verificaciones_bien es inmutable: una correccion es una verificacion nueva';

-- ---------- REGLAS QUE CRUZAN TABLAS (cuerpo con varias sentencias: necesitan DELIMITER) ----------
delimiter $$

-- [M2] Devolucion del empleado ligada a su entrega de origen (el vinculo es opcional).
create trigger trg_detalle_visita_bi before insert on detalle_visita for each row
begin
    declare v_tipo        varchar(20);
    declare v_material    varchar(30);
    declare v_cant_origen int unsigned;
    declare v_emp_origen  varchar(20);
    declare v_emp_nueva   varchar(20);
    declare v_ya          decimal(20,0);

    if new.id_detalle_origen is not null then
        select d.tipo_movimiento, d.id_material, d.cantidad, v.empleado_id
          into v_tipo, v_material, v_cant_origen, v_emp_origen
          from detalle_visita d
          join visitas v on v.id_visita = d.id_visita
         where d.id_detalle = new.id_detalle_origen;

        select empleado_id into v_emp_nueva from visitas where id_visita = new.id_visita;

        if v_tipo is null or v_tipo <> 'ENTREGA' then
            signal sqlstate '45000' set message_text = 'La entrega de origen no existe o no es de tipo ENTREGA';
        end if;
        if v_material <> new.id_material then
            signal sqlstate '45000' set message_text = 'La devolucion es de un material distinto al de la entrega de origen';
        end if;
        if v_emp_origen <> v_emp_nueva then
            signal sqlstate '45000' set message_text = 'La entrega de origen pertenece a otro ID de empleado';
        end if;

        select coalesce(sum(cantidad), 0) into v_ya
          from detalle_visita
         where id_detalle_origen = new.id_detalle_origen;

        if v_ya + new.cantidad > v_cant_origen then
            signal sqlstate '45000' set message_text = 'Se devolveria mas de lo que se entrego en esa linea';
        end if;
    end if;
end$$

-- [M1] Devolucion al proveedor: no mas de lo ingresado en esa linea (sumando devoluciones anteriores).
create trigger trg_devoluciones_proveedor_bi before insert on devoluciones_proveedor for each row
begin
    declare v_cant_ingreso int unsigned;
    declare v_ya           decimal(20,0);

    select cantidad into v_cant_ingreso
      from detalle_ingreso
     where id_detalle_ingreso = new.id_detalle_ingreso;

    if v_cant_ingreso is null then
        signal sqlstate '45000' set message_text = 'La linea de ingreso indicada no existe';
    end if;

    select coalesce(sum(cantidad), 0) into v_ya
      from devoluciones_proveedor
     where id_detalle_ingreso = new.id_detalle_ingreso;

    if v_ya + new.cantidad > v_cant_ingreso then
        signal sqlstate '45000' set message_text = 'Se devolveria mas de lo que ingreso en esa linea';
    end if;
end$$

-- [M4] Kardex: cadena de saldos + origen coherente con el tipo, el material y la cantidad.
create trigger trg_kardex_bi before insert on kardex for each row
begin
    declare v_stock    int unsigned;
    declare v_tipo     varchar(20);
    declare v_estado   varchar(25);
    declare v_material varchar(30);
    declare v_cant     int unsigned;

    -- 1) el saldo anterior debe ser el stock real del material en este momento
    select cantidad_material into v_stock from materiales where id_material = new.id_material;
    if v_stock is null or v_stock <> new.stock_anterior then
        signal sqlstate '45000' set message_text = 'kardex: stock_anterior no coincide con el stock actual del material';
    end if;

    -- 2) el origen debe ser la linea que de verdad origina el movimiento
    if new.tipo_movimiento in ('ENTREGA', 'EXTRAVIO', 'DEVOLUCION_EMPLEADO') then
        select tipo_movimiento, id_material, cantidad
          into v_tipo, v_material, v_cant
          from detalle_visita where id_detalle = new.id_detalle_visita;
        if v_tipo is null or v_tipo <> new.tipo_movimiento
           or v_material <> new.id_material or v_cant <> abs(new.cantidad_movimiento) then
            signal sqlstate '45000' set message_text = 'kardex: no coincide con la linea de la visita (tipo, material o cantidad)';
        end if;

    elseif new.tipo_movimiento = 'INGRESO' then
        select estado_material, id_material, cantidad
          into v_estado, v_material, v_cant
          from detalle_ingreso where id_detalle_ingreso = new.id_detalle_ingreso;
        if v_estado is null or v_estado <> 'BUEN_ESTADO'
           or v_material <> new.id_material or v_cant <> new.cantidad_movimiento then
            signal sqlstate '45000' set message_text = 'kardex: solo suma stock una linea de ingreso BUEN_ESTADO con el mismo material y cantidad';
        end if;

    elseif new.tipo_movimiento = 'DEVOLUCION_PROVEEDOR' then
        select di.estado_material, di.id_material, dp.cantidad
          into v_estado, v_material, v_cant
          from devoluciones_proveedor dp
          join detalle_ingreso di on di.id_detalle_ingreso = dp.id_detalle_ingreso
         where dp.id_devolucion = new.id_devolucion;
        if v_estado is null or v_estado <> 'BUEN_ESTADO'
           or v_material <> new.id_material or v_cant <> abs(new.cantidad_movimiento) then
            signal sqlstate '45000' set message_text = 'kardex: solo resta stock devolver una linea que entro como BUEN_ESTADO, con el mismo material y cantidad';
        end if;
    end if;
end$$

-- [M6] Una verificacion FALTANTE solo puede enlazar un reporte de tipo FALTA.
create trigger trg_verificaciones_bien_bi before insert on verificaciones_bien for each row
begin
    declare v_tipo varchar(20);

    if new.id_reporte is not null then
        select tipo_reporte into v_tipo from reportes where id_reporte = new.id_reporte;
        if v_tipo is null or v_tipo <> 'FALTA' then
            signal sqlstate '45000' set message_text = 'El reporte enlazado a un bien faltante debe ser de tipo FALTA';
        end if;
    end if;
end$$

-- [M7] Reporte APROBADO queda cerrado; el estado solo sigue PENDIENTE->OBSERVADO|APROBADO y OBSERVADO->PENDIENTE.
create trigger trg_reportes_bu before update on reportes for each row
begin
    if old.estado = 'APROBADO' then
        signal sqlstate '45000' set message_text = 'Un reporte APROBADO no se puede modificar';
    end if;
    if new.estado <> old.estado
       and not (old.estado = 'PENDIENTE' and new.estado in ('OBSERVADO', 'APROBADO'))
       and not (old.estado = 'OBSERVADO' and new.estado = 'PENDIENTE') then
        signal sqlstate '45000' set message_text = 'Transicion de estado no valida para el reporte';
    end if;
end$$

delimiter ;

-- Verificacion rapida: deben ser 23 triggers (18 de inmutabilidad + 5 de reglas).
select count(*) as triggers
  from information_schema.triggers
 where trigger_schema = 'inventario_recursos_humanos_in4av';
