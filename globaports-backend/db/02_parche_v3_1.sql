-- ============================================================================
-- GLOBAPORTS ERP - PARCHE v3.1  (ejecutar DESPUÉS de globaports_v3_completo.sql)
-- Es idempotente: se puede ejecutar más de una vez sin romper nada.
-- ============================================================================
BEGIN;

-- ----------------------------------------------------------------------------
-- 1. CORRELATIVOS (PED-2026-0001, REC-2026-0001, BIT-2026-0001, COT-2026-0001)
--    Reemplaza los códigos aleatorios (UUID recortado) por números secuenciales
--    por año, sin huecos ni colisiones, atómicos ante concurrencia.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS correlativos (
    id     BIGSERIAL PRIMARY KEY,
    tipo   VARCHAR(10) NOT NULL,
    anio   INT         NOT NULL,
    ultimo INT         NOT NULL DEFAULT 0,
    CONSTRAINT uq_correlativos_tipo_anio UNIQUE (tipo, anio)
);

-- Se inicializa con el máximo ya usado por los datos de prueba
INSERT INTO correlativos (tipo, anio, ultimo)
SELECT tipo, anio, MAX(n) FROM (
    SELECT split_part(id_pedido, '-', 1) AS tipo, split_part(id_pedido, '-', 2)::INT AS anio, split_part(id_pedido, '-', 3)::INT AS n
      FROM pedidos WHERE id_pedido ~ '^[A-Z]+-[0-9]{4}-[0-9]+$'
    UNION ALL
    SELECT split_part(codigo_recibo, '-', 1), split_part(codigo_recibo, '-', 2)::INT, split_part(codigo_recibo, '-', 3)::INT
      FROM pedido_pagos WHERE codigo_recibo ~ '^[A-Z]+-[0-9]{4}-[0-9]+$'
    UNION ALL
    SELECT split_part(codigo_bitacora, '-', 1), split_part(codigo_bitacora, '-', 2)::INT, split_part(codigo_bitacora, '-', 3)::INT
      FROM bitacora WHERE codigo_bitacora ~ '^[A-Z]+-[0-9]{4}-[0-9]+$'
) t
GROUP BY tipo, anio
ON CONFLICT (tipo, anio) DO UPDATE SET ultimo = GREATEST(correlativos.ultimo, EXCLUDED.ultimo);

-- ----------------------------------------------------------------------------
-- 2. INTEGRIDAD: defensa en profundidad contra sobrepagos (aunque falle la app)
-- ----------------------------------------------------------------------------
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_pedidos_pagado_valido') THEN
        ALTER TABLE pedidos ADD CONSTRAINT ck_pedidos_pagado_valido
            CHECK (total_pedido >= 0 AND total_pagado >= 0 AND total_pagado <= total_pedido);
    END IF;
END $$;

-- ----------------------------------------------------------------------------
-- 3. ÍNDICES en llaves foráneas y filtros frecuentes
-- ----------------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_pedidos_vendedor        ON pedidos(usuario_vendedor_id, fecha_ingreso DESC);
CREATE INDEX IF NOT EXISTS idx_pedidos_cliente         ON pedidos(cliente_id);
CREATE INDEX IF NOT EXISTS idx_pedidos_entrega         ON pedidos(fecha_entrega_comprometida);
CREATE INDEX IF NOT EXISTS idx_detalle_codigo_item     ON detalle_pedido(codigo_item);
CREATE INDEX IF NOT EXISTS idx_pagos_usuario_cobro     ON pedido_pagos(usuario_cobro_id);
CREATE INDEX IF NOT EXISTS idx_bitacora_usuario        ON bitacora(usuario_id);
CREATE INDEX IF NOT EXISTS idx_bitacora_pedido_fecha   ON bitacora(pedido_id, fecha_hora DESC);

-- ----------------------------------------------------------------------------
-- 4. CONTRASEÑAS DE PRUEBA
--    El hash original del script v3 NO corresponde a "Globaports2026*"
--    (el login habría fallado siempre). Este hash BCrypt (cost 12) sí.
-- ----------------------------------------------------------------------------
UPDATE usuario_credenciales
   SET password_hash = '$2b$12$xDXVd6JD5OU6MzuvmICUBOA5I4rLl/5eTUqU6eNhB/D2nxqHs2Eu.',
       intentos_fallidos = 0,
       bloqueado_hasta = NULL
 WHERE username IN ('gpizarro', 'nramos', 'cmendoza', 'rvargas', 'lfernandez');

COMMIT;
