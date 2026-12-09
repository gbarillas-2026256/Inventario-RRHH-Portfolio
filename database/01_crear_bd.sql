-- ============================================================
-- 01_crear_bd.sql
-- Crea la base de datos. NO tiene DROP: si la base ya existe no la toca.
-- Para migrar desde la v2 ver migracion/migracion_desde_v2.sql (migracion por copia, nunca sobre esta base).
-- ============================================================

create database if not exists inventario_recursos_humanos_in4av
    character set utf8mb4
    collate utf8mb4_0900_ai_ci;   -- ai_ci: busquedas sin distinguir tildes ni mayusculas

use inventario_recursos_humanos_in4av;
