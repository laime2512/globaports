-- ============================================================================
-- GLOBAPORTS - PARCHE 03: modelo de precios del Excel "COTIZADOR"
--   * precio por m2 (puertas/ventanas/vidrieras) o por ml (marcos/cubrejuntas/zocalo)
--   * tarifas fijas por UNIDAD segun categoria: solo hoja (descuento), barnizado, instalacion
--     (urbano / rural)
--   * zona, comision (Bs) y redondeo a la decena en el pedido
--   * campos tecnicos del detalle pasan a ser opcionales en la etapa de COTIZACION
--     (se completan en la "Planilla" al confirmar el pedido)
-- Idempotente: se puede ejecutar varias veces.  Requiere haber ejecutado 01 y 02.
-- ============================================================================
BEGIN;

-- 1. Tarifas por categoria (hoja "Datos", columnas A-F) -----------------------
ALTER TABLE categorias
    ADD COLUMN IF NOT EXISTS tarifa_solo_hoja      NUMERIC(12,2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tarifa_barniz_urbano  NUMERIC(12,2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tarifa_barniz_rural   NUMERIC(12,2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tarifa_instal_urbano  NUMERIC(12,2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tarifa_instal_rural   NUMERIC(12,2) NOT NULL DEFAULT 0;

-- unidad de cobro: 'm2' | 'ml'  (ya permitido por el CHECK original)
INSERT INTO categorias (codigo, nombre, descripcion, unidad_cobro, requiere_fabricacion,
                        tarifa_solo_hoja, tarifa_barniz_urbano, tarifa_instal_urbano, tarifa_instal_rural, tarifa_barniz_rural)
VALUES
 ('PLACA',      'Puertas de Placa',          'Puertas prensadas de interior',            'm2', TRUE, 300, 350, 100, 130, 350),
 ('P_MACIZA',   'Puertas Macizas',           'Puertas en madera maciza',                 'm2', TRUE, 300, 350, 100, 130, 350),
 ('P_MACIZA_B', 'Puertas Macizas B',         'Puertas macizas linea B',                  'm2', TRUE,   0,   0,   0,   0,   0),
 ('MADERA',     'Puertas de Madera Natural', 'Puertas tablereadas',                      'm2', TRUE, 300, 350, 100, 130, 350),
 ('VIDRIERAS',  'Vidrieras',                 'Puertas vidriera',                         'm2', TRUE, 300,   0,   0,   0,   0),
 ('VENTANA',    'Ventanas',                  'Ventanas de madera',                       'm2', TRUE, 300,   0,   0,   0,   0),
 ('MARCO',      'Marcos de Madera',          'Marcos estandar, semicajon y cajon',       'ml', TRUE,   0, 100,  80, 100, 120),
 ('CUBREJUNTA', 'Cubrejuntas',               'Tapajuntas de 6 cm y 9 cm',                'ml', FALSE,  0,   0,  11,  17,   0),
 ('ZOCALO',     'Zocalos',                   'Zocalo estandar',                          'ml', FALSE,  0,   0,   0,   0,   0)
ON CONFLICT (codigo) DO UPDATE SET
    nombre = EXCLUDED.nombre, descripcion = EXCLUDED.descripcion, unidad_cobro = EXCLUDED.unidad_cobro,
    requiere_fabricacion = EXCLUDED.requiere_fabricacion, estado = 'ACTIVO',
    tarifa_solo_hoja = EXCLUDED.tarifa_solo_hoja,
    tarifa_barniz_urbano = EXCLUDED.tarifa_barniz_urbano, tarifa_barniz_rural = EXCLUDED.tarifa_barniz_rural,
    tarifa_instal_urbano = EXCLUDED.tarifa_instal_urbano, tarifa_instal_rural = EXCLUDED.tarifa_instal_rural;

-- 2. Catalogo nuevo (hoja "Hoja3" + hoja "Datos" para MADERA y P_MACIZA_B) -----
--    precio_con_factura = precio * 1.13 (igual que la columna "Precio cf" del Excel)
--    precio_barnizado_unit / precio_instalacion_unit quedan en 0: ahora viven en la categoria.
--    tiempo_est_prod_dias y costo_produccion_est son ESTIMACIONES a revisar.
CREATE TEMP TABLE _cat_nuevo (codigo_item VARCHAR(20), cat VARCHAR(20), espec VARCHAR(180), precio NUMERIC(12,2), dias INT) ON COMMIT DROP;
INSERT INTO _cat_nuevo VALUES
 ('PLA-E','PLACA','Puerta y marco estándar',750,4),
 ('PLA-S','PLACA','Puerta y marco semicajón',830,5),
 ('PLA-C','PLACA','Puerta y marco cajón',930,5),
 ('MAC-E','P_MACIZA','Puerta y marco estándar',950,8),
 ('MAC-S','P_MACIZA','Puerta y marco semicajón',1100,8),
 ('MAC-C','P_MACIZA','Puerta y marco cajón',1150,8),
 ('MAC-ED','P_MACIZA','Puerta y marco estándar Doble Cara',1150,8),
 ('MAC-SD','P_MACIZA','Puerta y marco semicajón Doble Cara',1300,8),
 ('MAC-CD','P_MACIZA','Puerta y marco cajón Doble Cara',1350,8),
 ('MCB-E','P_MACIZA_B','Puerta y marco estándar',630,8),
 ('MCB-S','P_MACIZA_B','Puerta y marco semicajón',660,8),
 ('MCB-C','P_MACIZA_B','Puerta y marco cajón',690,8),
 ('MCB-ED','P_MACIZA_B','Puerta y marco estándar Doble Cara',750,8),
 ('MCB-SD','P_MACIZA_B','Puerta y marco semicajón Doble Cara',780,8),
 ('MCB-CD','P_MACIZA_B','Puerta y marco cajón Doble Cara',810,8),
 ('MAD-E','MADERA','Puerta y marco estándar',925,6),
 ('MAD-S','MADERA','Puerta y marco semicajón',1025,6),
 ('MAD-C','MADERA','Puerta y marco cajón (personalizado)',1125,6),
 ('VID-E','VIDRIERAS','Puerta y marco estándar',675,6),
 ('VID-S','VIDRIERAS','Puerta y marco semicajón',775,6),
 ('VID-C','VIDRIERAS','Puerta y marco cajón (personalizado)',875,6),
 ('VEN-E','VENTANA','Estándar',675,4),
 ('VEN-S','VENTANA','Semicajon',765,4),
 ('VEN-C','VENTANA','Cajón',825,4),
 ('MEA','MARCO','Marco Estándar',110,2),
 ('MSA','MARCO','Marco Semicajón',180,2),
 ('MCA','MARCO','Marco Cajón',260,2),
 ('CUB-6','CUBREJUNTA','DE 6 cm.',40,1),
 ('CUB-9','CUBREJUNTA','DE 9 cm.',60,1),
 ('ZOC-E','ZOCALO','Estándar',65,1);

INSERT INTO catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, costo_produccion_est,
                      precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit,
                      tiempo_est_prod_dias, estado)
SELECT n.codigo_item, c.id, n.espec, n.cat || ' ' || n.espec, 0,
       n.precio, ROUND(n.precio * 1.13, 2), 0, 0, n.dias, 'ACTIVO'
FROM _cat_nuevo n JOIN categorias c ON c.codigo = n.cat
ON CONFLICT (codigo_item) DO UPDATE SET
    categoria_id = EXCLUDED.categoria_id, especificacion = EXCLUDED.especificacion,
    precio_base = EXCLUDED.precio_base, precio_con_factura = EXCLUDED.precio_con_factura,
    estado = 'ACTIVO', fecha_actualizacion = CURRENT_TIMESTAMP;

-- Los items del seed original (CAT-001..007) usaban otro modelo: se desactivan
-- (no se borran porque los pedidos de prueba los referencian).
UPDATE catalogo SET estado = 'INACTIVO' WHERE codigo_item LIKE 'CAT-%' AND estado <> 'INACTIVO';

-- 3. Pedido: zona, comision y redondeo -------------------------------------
ALTER TABLE pedidos
    ADD COLUMN IF NOT EXISTS zona      VARCHAR(10)   NOT NULL DEFAULT 'URBANO',
    ADD COLUMN IF NOT EXISTS comision  NUMERIC(12,2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS redondeo  BOOLEAN       NOT NULL DEFAULT FALSE,
    -- "Planilla" de confirmacion: medidas finales + detalle por item, firmada por cliente / obra / vendedor
    ADD COLUMN IF NOT EXISTS planilla_confirmada BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE pedidos DROP CONSTRAINT IF EXISTS ck_pedidos_zona;
ALTER TABLE pedidos ADD CONSTRAINT ck_pedidos_zona CHECK (zona IN ('URBANO','RURAL'));
ALTER TABLE pedidos DROP CONSTRAINT IF EXISTS ck_pedidos_comision;
ALTER TABLE pedidos ADD CONSTRAINT ck_pedidos_comision CHECK (comision >= 0);

-- 4. Detalle: solo hoja, precio por medida y campos tecnicos opcionales -------
ALTER TABLE detalle_pedido
    ADD COLUMN IF NOT EXISTS solo_hoja               BOOLEAN       NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS descuento_solo_hoja     NUMERIC(12,2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS precio_medida_aplicado  NUMERIC(12,2) NOT NULL DEFAULT 0;

-- medidas: cm; 0 permitido (cubrejunta no usa ancho, zocalo no usa alto, cotizacion sin medida final)
ALTER TABLE detalle_pedido DROP CONSTRAINT IF EXISTS detalle_pedido_alto_cm_check;
ALTER TABLE detalle_pedido DROP CONSTRAINT IF EXISTS detalle_pedido_ancho_cm_check;
ALTER TABLE detalle_pedido DROP CONSTRAINT IF EXISTS ck_detalle_alto_cm;
ALTER TABLE detalle_pedido DROP CONSTRAINT IF EXISTS ck_detalle_ancho_cm;
ALTER TABLE detalle_pedido ADD CONSTRAINT ck_detalle_alto_cm  CHECK (alto_cm  >= 0);
ALTER TABLE detalle_pedido ADD CONSTRAINT ck_detalle_ancho_cm CHECK (ancho_cm >= 0);

ALTER TABLE detalle_pedido
    ALTER COLUMN tipo_marco_especificacion DROP NOT NULL,
    ALTER COLUMN modelo_diseno             DROP NOT NULL,
    ALTER COLUMN color_acabado             DROP NOT NULL,
    ALTER COLUMN sentido_apertura          DROP NOT NULL;

COMMIT;
