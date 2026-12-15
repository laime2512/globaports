-- ============================================================================
-- GLOBAPORTS - PARCHE 04 (OPCIONAL): eliminar las etapas de producción
-- La aplicación ya NO usa la tabla orden_produccion_etapas. Dejarla no causa ningún problema.
-- Ejecute este script solo si quiere borrarla. ES DESTRUCTIVO: se pierde el historial de etapas.
-- Haga antes una copia:  pg_dump -U postgres -d globaports_db -t orden_produccion_etapas > etapas_respaldo.sql
-- ============================================================================
BEGIN;
DROP TABLE IF EXISTS orden_produccion_etapas;
COMMIT;
