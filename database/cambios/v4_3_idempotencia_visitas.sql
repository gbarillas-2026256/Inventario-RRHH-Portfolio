-- ============================================================
-- v4_3_idempotencia_visitas.sql
-- Actualiza una base v4.2 sin borrar filas. Requiere v4.2.
-- Ejecutar UNA vez sobre la base activa.
-- ============================================================

-- NULL conserva las visitas historicas. Para cada visita nueva, la app envia
-- un UUID generado una vez al abrir la pantalla; UNIQUE evita el doble envio.
alter table visitas
    add column uuid_operacion char(36) null after renglon,
    add constraint uq_visitas_operacion unique (uuid_operacion),
    add constraint ck_visitas_uuid check (uuid_operacion is null or uuid_operacion regexp
        '^[0-9A-Fa-f]{8}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}-[0-9A-Fa-f]{12}$');
