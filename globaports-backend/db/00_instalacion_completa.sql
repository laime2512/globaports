-- ============================================================================
-- GLOBAPORTS ERP - INSTALACIÓN COMPLETA (base de datos nueva y limpia)
-- Equivale a: script base v3 + parche 02 + parche 03, ya aplicados, SIN pedidos de ejemplo
-- y SIN la tabla de etapas de producción (ya no se usa).
-- Contiene: tablas, triggers, vistas, roles/permisos/menús, catálogo de 30 ítems y UN usuario
-- administrador (usuario: gpizarro). Su contraseña la define el instalador (deploy/instalar-servidor.sh)
-- o, si carga este archivo a mano, es la inicial de ejemplo: CÁMBIELA DE INMEDIATO.
-- Uso:  psql -v ON_ERROR_STOP=1 -d globaports_db -f 00_instalacion_completa.sql
-- ============================================================================
--
-- PostgreSQL database dump
--


-- Dumped from database version 16.15 (Ubuntu 16.15-0ubuntu0.24.04.1)
-- Dumped by pg_dump version 16.15 (Ubuntu 16.15-0ubuntu0.24.04.1)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Name: fn_actualizar_saldo_pedido(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.fn_actualizar_saldo_pedido() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_pedido_id VARCHAR(25);
    v_total_pagado NUMERIC(12, 2);
    v_total_pedido NUMERIC(12, 2);
BEGIN
    v_pedido_id := COALESCE(NEW.pedido_id, OLD.pedido_id);

    SELECT COALESCE(SUM(
        CASE WHEN tipo_pago = 'DEVOLUCION' THEN -monto ELSE monto END
    ), 0.00)
    INTO v_total_pagado
    FROM pedido_pagos
    WHERE pedido_id = v_pedido_id AND estado_recibo = 'VALIDADO';

    SELECT total_pedido INTO v_total_pedido FROM pedidos WHERE id_pedido = v_pedido_id;

    UPDATE pedidos
    SET total_pagado = v_total_pagado,
        estado_pago = CASE
            WHEN v_total_pagado <= 0 THEN 'PENDIENTE'
            WHEN v_total_pagado >= v_total_pedido AND v_total_pedido > 0 THEN 'PAGADO'
            ELSE 'PARCIAL'
        END
    WHERE id_pedido = v_pedido_id;

    RETURN NEW;
END;
$$;


--
-- Name: fn_fechas_hito_pedido(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.fn_fechas_hito_pedido() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    IF NEW.estado_actual IS DISTINCT FROM OLD.estado_actual THEN
        IF NEW.estado_actual = 'EN_PRODUCCION' AND NEW.fecha_inicio_produccion IS NULL THEN
            NEW.fecha_inicio_produccion := CURRENT_TIMESTAMP;
        ELSIF NEW.estado_actual IN ('CONTROL_CALIDAD', 'LISTO_ENTREGA') AND NEW.fecha_fin_produccion IS NULL THEN
            NEW.fecha_fin_produccion := CURRENT_TIMESTAMP;
        ELSIF NEW.estado_actual = 'ENTREGADO' AND NEW.fecha_entrega_real IS NULL THEN
            NEW.fecha_entrega_real := CURRENT_TIMESTAMP;
        END IF;
    END IF;
    RETURN NEW;
END;
$$;


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: bitacora; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.bitacora (
    id bigint NOT NULL,
    codigo_bitacora character varying(25) NOT NULL,
    fecha_hora timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    pedido_id character varying(25) NOT NULL,
    estado_anterior character varying(25),
    estado_nuevo character varying(25) NOT NULL,
    usuario_id bigint NOT NULL,
    rol_ejecutor character varying(40) NOT NULL,
    observaciones text
);


--
-- Name: bitacora_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.bitacora_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: bitacora_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.bitacora_id_seq OWNED BY public.bitacora.id;


--
-- Name: catalogo; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.catalogo (
    codigo_item character varying(20) NOT NULL,
    categoria_id bigint NOT NULL,
    especificacion character varying(180) NOT NULL,
    descripcion_completa text,
    material_principal character varying(80),
    costo_produccion_est numeric(12,2) DEFAULT 0.00 NOT NULL,
    precio_base numeric(12,2) NOT NULL,
    precio_con_factura numeric(12,2) NOT NULL,
    precio_barnizado_unit numeric(12,2) DEFAULT 0.00 NOT NULL,
    precio_instalacion_unit numeric(12,2) DEFAULT 0.00 NOT NULL,
    tiempo_est_prod_dias integer DEFAULT 3 NOT NULL,
    estado character varying(20) DEFAULT 'ACTIVO'::character varying NOT NULL,
    fecha_actualizacion timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT catalogo_costo_produccion_est_check CHECK ((costo_produccion_est >= (0)::numeric)),
    CONSTRAINT catalogo_estado_check CHECK (((estado)::text = ANY ((ARRAY['ACTIVO'::character varying, 'INACTIVO'::character varying])::text[]))),
    CONSTRAINT catalogo_precio_base_check CHECK ((precio_base >= (0)::numeric)),
    CONSTRAINT catalogo_precio_con_factura_check CHECK ((precio_con_factura >= (0)::numeric)),
    CONSTRAINT catalogo_tiempo_est_prod_dias_check CHECK ((tiempo_est_prod_dias > 0))
);


--
-- Name: categorias; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.categorias (
    id bigint NOT NULL,
    codigo character varying(20) NOT NULL,
    nombre character varying(80) NOT NULL,
    descripcion character varying(250),
    unidad_cobro character varying(10) NOT NULL,
    requiere_fabricacion boolean DEFAULT true NOT NULL,
    estado character varying(20) DEFAULT 'ACTIVO'::character varying NOT NULL,
    tarifa_solo_hoja numeric(12,2) DEFAULT 0 NOT NULL,
    tarifa_barniz_urbano numeric(12,2) DEFAULT 0 NOT NULL,
    tarifa_barniz_rural numeric(12,2) DEFAULT 0 NOT NULL,
    tarifa_instal_urbano numeric(12,2) DEFAULT 0 NOT NULL,
    tarifa_instal_rural numeric(12,2) DEFAULT 0 NOT NULL,
    CONSTRAINT categorias_estado_check CHECK (((estado)::text = ANY ((ARRAY['ACTIVO'::character varying, 'INACTIVO'::character varying])::text[]))),
    CONSTRAINT categorias_unidad_cobro_check CHECK (((unidad_cobro)::text = ANY ((ARRAY['m2'::character varying, 'ml'::character varying, 'u'::character varying])::text[])))
);


--
-- Name: categorias_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.categorias_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: categorias_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.categorias_id_seq OWNED BY public.categorias.id;


--
-- Name: clientes; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.clientes (
    id bigint NOT NULL,
    ci_nit character varying(30) NOT NULL,
    nombres character varying(120) NOT NULL,
    apellido_paterno character varying(100),
    apellido_materno character varying(100),
    razon_social character varying(200),
    celular character varying(30) NOT NULL,
    telefono_alternativo character varying(30),
    email character varying(150),
    direccion_obra text,
    tipo_cliente character varying(20) DEFAULT 'Personal'::character varying NOT NULL,
    estado character varying(20) DEFAULT 'ACTIVO'::character varying NOT NULL,
    fecha_registro timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT clientes_estado_check CHECK (((estado)::text = ANY ((ARRAY['ACTIVO'::character varying, 'INACTIVO'::character varying])::text[]))),
    CONSTRAINT clientes_tipo_cliente_check CHECK (((tipo_cliente)::text = ANY ((ARRAY['Personal'::character varying, 'Empresa'::character varying, 'Constructora'::character varying])::text[])))
);


--
-- Name: clientes_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.clientes_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: clientes_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.clientes_id_seq OWNED BY public.clientes.id;


--
-- Name: correlativos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.correlativos (
    id bigint NOT NULL,
    tipo character varying(10) NOT NULL,
    anio integer NOT NULL,
    ultimo integer DEFAULT 0 NOT NULL
);


--
-- Name: correlativos_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.correlativos_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: correlativos_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.correlativos_id_seq OWNED BY public.correlativos.id;


--
-- Name: detalle_pedido; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.detalle_pedido (
    id bigint NOT NULL,
    pedido_id character varying(25) NOT NULL,
    codigo_item character varying(20) NOT NULL,
    tipo_puerta character varying(60) NOT NULL,
    tipo_marco_especificacion character varying(150),
    modelo_diseno character varying(100),
    color_acabado character varying(120),
    sentido_apertura character varying(60),
    ubicacion_ambiente character varying(100),
    alto_cm numeric(8,2) NOT NULL,
    ancho_cm numeric(8,2) NOT NULL,
    espesor_hoja_mm numeric(6,2) DEFAULT 45.00,
    muro_jamba_cm numeric(8,2) DEFAULT 0 NOT NULL,
    incluye_barnizado boolean DEFAULT false NOT NULL,
    costo_barnizado_aplicado numeric(12,2) DEFAULT 0.00 NOT NULL,
    incluye_instalacion boolean DEFAULT false NOT NULL,
    costo_instalacion_aplicado numeric(12,2) DEFAULT 0.00 NOT NULL,
    incluye_cerradura boolean DEFAULT false NOT NULL,
    detalle_herrajes character varying(150),
    cantidad integer NOT NULL,
    area_total numeric(10,2) NOT NULL,
    costo_unitario_snapshot numeric(12,2) DEFAULT 0.00 NOT NULL,
    precio_unitario numeric(12,2) NOT NULL,
    subtotal numeric(12,2) NOT NULL,
    estado_fabricacion_item character varying(25) DEFAULT 'PENDIENTE'::character varying NOT NULL,
    notas_tecnicas_taller text,
    solo_hoja boolean DEFAULT false NOT NULL,
    descuento_solo_hoja numeric(12,2) DEFAULT 0 NOT NULL,
    precio_medida_aplicado numeric(12,2) DEFAULT 0 NOT NULL,
    CONSTRAINT ck_detalle_alto_cm CHECK ((alto_cm >= (0)::numeric)),
    CONSTRAINT ck_detalle_ancho_cm CHECK ((ancho_cm >= (0)::numeric)),
    CONSTRAINT detalle_pedido_cantidad_check CHECK ((cantidad > 0)),
    CONSTRAINT detalle_pedido_estado_fabricacion_item_check CHECK (((estado_fabricacion_item)::text = ANY ((ARRAY['PENDIENTE'::character varying, 'EN_PROCESO'::character varying, 'TERMINADO'::character varying, 'CON_OBSERVACION'::character varying])::text[])))
);


--
-- Name: detalle_pedido_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.detalle_pedido_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: detalle_pedido_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.detalle_pedido_id_seq OWNED BY public.detalle_pedido.id;


--
-- Name: modulos_menu; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.modulos_menu (
    id bigint NOT NULL,
    codigo character varying(50) NOT NULL,
    etiqueta character varying(80) NOT NULL,
    ruta_frontend character varying(150) NOT NULL,
    icono character varying(60),
    padre_id bigint,
    orden integer DEFAULT 0 NOT NULL,
    estado character varying(20) DEFAULT 'ACTIVO'::character varying NOT NULL,
    CONSTRAINT modulos_menu_estado_check CHECK (((estado)::text = ANY ((ARRAY['ACTIVO'::character varying, 'INACTIVO'::character varying])::text[])))
);


--
-- Name: modulos_menu_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.modulos_menu_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: modulos_menu_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.modulos_menu_id_seq OWNED BY public.modulos_menu.id;


--
-- Name: pedido_pagos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pedido_pagos (
    id bigint NOT NULL,
    codigo_recibo character varying(25) NOT NULL,
    pedido_id character varying(25) NOT NULL,
    fecha_pago timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    tipo_pago character varying(20) NOT NULL,
    metodo_pago character varying(25) NOT NULL,
    monto numeric(12,2) NOT NULL,
    referencia_comprobante character varying(80),
    banco_origen character varying(80),
    usuario_cobro_id bigint NOT NULL,
    estado_recibo character varying(20) DEFAULT 'VALIDADO'::character varying NOT NULL,
    motivo_anulacion text,
    observaciones text,
    CONSTRAINT pedido_pagos_estado_recibo_check CHECK (((estado_recibo)::text = ANY ((ARRAY['VALIDADO'::character varying, 'ANULADO'::character varying])::text[]))),
    CONSTRAINT pedido_pagos_metodo_pago_check CHECK (((metodo_pago)::text = ANY ((ARRAY['EFECTIVO'::character varying, 'TRANSFERENCIA_BANCARIA'::character varying, 'QR_SIMPLE'::character varying, 'TARJETA'::character varying, 'CHEQUE'::character varying])::text[]))),
    CONSTRAINT pedido_pagos_monto_check CHECK ((monto > (0)::numeric)),
    CONSTRAINT pedido_pagos_tipo_pago_check CHECK (((tipo_pago)::text = ANY ((ARRAY['ADELANTO'::character varying, 'ABONO_PARCIAL'::character varying, 'SALDO_FINAL'::character varying, 'DEVOLUCION'::character varying])::text[])))
);


--
-- Name: pedido_pagos_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.pedido_pagos_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: pedido_pagos_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.pedido_pagos_id_seq OWNED BY public.pedido_pagos.id;


--
-- Name: pedidos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.pedidos (
    id_pedido character varying(25) NOT NULL,
    tipo_documento character varying(15) DEFAULT 'PEDIDO'::character varying NOT NULL,
    fecha_ingreso timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    fecha_validez_cotizacion date,
    usuario_vendedor_id bigint NOT NULL,
    cliente_id bigint NOT NULL,
    nombre_cliente_snapshot character varying(200) NOT NULL,
    ci_nit_snapshot character varying(30) NOT NULL,
    celular_cliente_snapshot character varying(30) NOT NULL,
    direccion_entrega text,
    requiere_envio boolean DEFAULT false NOT NULL,
    con_factura boolean DEFAULT false NOT NULL,
    numero_factura character varying(50),
    subtotal_productos numeric(12,2) DEFAULT 0.00 NOT NULL,
    descuento_global numeric(12,2) DEFAULT 0.00 NOT NULL,
    costo_envio numeric(12,2) DEFAULT 0.00 NOT NULL,
    total_pedido numeric(12,2) DEFAULT 0.00 NOT NULL,
    total_pagado numeric(12,2) DEFAULT 0.00 NOT NULL,
    saldo_pendiente numeric(12,2) GENERATED ALWAYS AS ((total_pedido - total_pagado)) STORED,
    estado_pago character varying(20) DEFAULT 'PENDIENTE'::character varying NOT NULL,
    prioridad character varying(15) DEFAULT 'NORMAL'::character varying NOT NULL,
    fecha_entrega_comprometida date NOT NULL,
    fecha_inicio_produccion timestamp without time zone,
    fecha_fin_produccion timestamp without time zone,
    fecha_entrega_real timestamp without time zone,
    estado_actual character varying(25) DEFAULT 'INGRESO'::character varying NOT NULL,
    motivo_anulacion text,
    observaciones_generales text,
    zona character varying(10) DEFAULT 'URBANO'::character varying NOT NULL,
    comision numeric(12,2) DEFAULT 0 NOT NULL,
    redondeo boolean DEFAULT false NOT NULL,
    CONSTRAINT ck_pedidos_comision CHECK ((comision >= (0)::numeric)),
    CONSTRAINT ck_pedidos_pagado_valido CHECK (((total_pedido >= (0)::numeric) AND (total_pagado >= (0)::numeric) AND (total_pagado <= total_pedido))),
    CONSTRAINT ck_pedidos_zona CHECK (((zona)::text = ANY ((ARRAY['URBANO'::character varying, 'RURAL'::character varying])::text[]))),
    CONSTRAINT pedidos_costo_envio_check CHECK ((costo_envio >= (0)::numeric)),
    CONSTRAINT pedidos_descuento_global_check CHECK ((descuento_global >= (0)::numeric)),
    CONSTRAINT pedidos_estado_actual_check CHECK (((estado_actual)::text = ANY ((ARRAY['COTIZACION'::character varying, 'INGRESO'::character varying, 'EN_PRODUCCION'::character varying, 'CONTROL_CALIDAD'::character varying, 'LISTO_ENTREGA'::character varying, 'ENTREGADO'::character varying, 'ANULADO'::character varying])::text[]))),
    CONSTRAINT pedidos_estado_pago_check CHECK (((estado_pago)::text = ANY ((ARRAY['PENDIENTE'::character varying, 'PARCIAL'::character varying, 'PAGADO'::character varying, 'DEVUELTO'::character varying])::text[]))),
    CONSTRAINT pedidos_prioridad_check CHECK (((prioridad)::text = ANY ((ARRAY['BAJA'::character varying, 'NORMAL'::character varying, 'ALTA'::character varying, 'URGENTE'::character varying])::text[]))),
    CONSTRAINT pedidos_tipo_documento_check CHECK (((tipo_documento)::text = ANY ((ARRAY['COTIZACION'::character varying, 'PEDIDO'::character varying])::text[])))
);


--
-- Name: permisos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.permisos (
    id bigint NOT NULL,
    codigo character varying(80) NOT NULL,
    modulo character varying(50) NOT NULL,
    descripcion character varying(200) NOT NULL
);


--
-- Name: permisos_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.permisos_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: permisos_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.permisos_id_seq OWNED BY public.permisos.id;


--
-- Name: rol_menus; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.rol_menus (
    rol_id bigint NOT NULL,
    menu_id bigint NOT NULL
);


--
-- Name: rol_permisos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.rol_permisos (
    rol_id bigint NOT NULL,
    permiso_id bigint NOT NULL
);


--
-- Name: roles; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.roles (
    id bigint NOT NULL,
    codigo character varying(40) NOT NULL,
    nombre character varying(80) NOT NULL,
    descripcion text,
    estado character varying(20) DEFAULT 'ACTIVO'::character varying NOT NULL,
    fecha_creacion timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT roles_estado_check CHECK (((estado)::text = ANY ((ARRAY['ACTIVO'::character varying, 'INACTIVO'::character varying])::text[])))
);


--
-- Name: roles_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.roles_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: roles_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.roles_id_seq OWNED BY public.roles.id;


--
-- Name: usuario_credenciales; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.usuario_credenciales (
    usuario_id bigint NOT NULL,
    username character varying(60) NOT NULL,
    password_hash character varying(255) NOT NULL,
    debe_cambiar_password boolean DEFAULT true NOT NULL,
    intentos_fallidos integer DEFAULT 0 NOT NULL,
    bloqueado_hasta timestamp without time zone,
    ultimo_acceso timestamp without time zone,
    fecha_cambio_password timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL
);


--
-- Name: usuarios; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.usuarios (
    id bigint NOT NULL,
    ci character varying(20) NOT NULL,
    nombres character varying(100) NOT NULL,
    apellido_paterno character varying(100) NOT NULL,
    apellido_materno character varying(100),
    nombre_completo character varying(250) NOT NULL,
    email character varying(150),
    telefono character varying(30),
    rol_id bigint NOT NULL,
    area_asignada character varying(120) NOT NULL,
    estado character varying(20) DEFAULT 'ACTIVO'::character varying NOT NULL,
    fecha_creacion timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    fecha_actualizacion timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT usuarios_estado_check CHECK (((estado)::text = ANY ((ARRAY['ACTIVO'::character varying, 'INACTIVO'::character varying, 'SUSPENDIDO'::character varying])::text[])))
);


--
-- Name: usuarios_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.usuarios_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: usuarios_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.usuarios_id_seq OWNED BY public.usuarios.id;


--
-- Name: vw_reporte_general_pedidos; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.vw_reporte_general_pedidos AS
SELECT
    NULL::character varying(25) AS id_pedido,
    NULL::character varying(15) AS tipo_documento,
    NULL::timestamp without time zone AS fecha_ingreso,
    NULL::date AS fecha_entrega_comprometida,
    NULL::timestamp without time zone AS fecha_entrega_real,
    NULL::text AS indicador_cumplimiento,
    NULL::character varying(25) AS estado_actual,
    NULL::character varying(15) AS prioridad,
    NULL::character varying(200) AS cliente,
    NULL::character varying(30) AS ci_nit,
    NULL::character varying(30) AS celular,
    NULL::character varying(250) AS vendedor,
    NULL::boolean AS con_factura,
    NULL::bigint AS total_unidades,
    NULL::numeric AS total_m2,
    NULL::numeric(12,2) AS total_pedido,
    NULL::numeric AS costo_estimado_total,
    NULL::numeric AS margen_bruto_estimado,
    NULL::numeric(12,2) AS total_pagado,
    NULL::numeric(12,2) AS saldo_pendiente,
    NULL::character varying(20) AS estado_pago;


--
-- Name: vw_reporte_recaudacion_pagos; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.vw_reporte_recaudacion_pagos AS
 SELECT pp.id AS pago_id,
    pp.codigo_recibo,
    (pp.fecha_pago)::date AS fecha,
    pp.fecha_pago AS fecha_hora,
    pp.pedido_id,
    p.nombre_cliente_snapshot AS cliente,
    pp.tipo_pago,
    pp.metodo_pago,
    pp.monto,
    pp.referencia_comprobante,
    u.nombre_completo AS cobrado_por,
    pp.estado_recibo
   FROM ((public.pedido_pagos pp
     JOIN public.pedidos p ON (((pp.pedido_id)::text = (p.id_pedido)::text)))
     JOIN public.usuarios u ON ((pp.usuario_cobro_id = u.id)));


--
-- Name: bitacora id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bitacora ALTER COLUMN id SET DEFAULT nextval('public.bitacora_id_seq'::regclass);


--
-- Name: categorias id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.categorias ALTER COLUMN id SET DEFAULT nextval('public.categorias_id_seq'::regclass);


--
-- Name: clientes id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.clientes ALTER COLUMN id SET DEFAULT nextval('public.clientes_id_seq'::regclass);


--
-- Name: correlativos id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correlativos ALTER COLUMN id SET DEFAULT nextval('public.correlativos_id_seq'::regclass);


--
-- Name: detalle_pedido id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalle_pedido ALTER COLUMN id SET DEFAULT nextval('public.detalle_pedido_id_seq'::regclass);


--
-- Name: modulos_menu id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.modulos_menu ALTER COLUMN id SET DEFAULT nextval('public.modulos_menu_id_seq'::regclass);


--
-- Name: pedido_pagos id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pedido_pagos ALTER COLUMN id SET DEFAULT nextval('public.pedido_pagos_id_seq'::regclass);


--
-- Name: permisos id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.permisos ALTER COLUMN id SET DEFAULT nextval('public.permisos_id_seq'::regclass);


--
-- Name: roles id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.roles ALTER COLUMN id SET DEFAULT nextval('public.roles_id_seq'::regclass);


--
-- Name: usuarios id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios ALTER COLUMN id SET DEFAULT nextval('public.usuarios_id_seq'::regclass);


--
-- Name: bitacora bitacora_codigo_bitacora_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bitacora
    ADD CONSTRAINT bitacora_codigo_bitacora_key UNIQUE (codigo_bitacora);


--
-- Name: bitacora bitacora_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bitacora
    ADD CONSTRAINT bitacora_pkey PRIMARY KEY (id);


--
-- Name: catalogo catalogo_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.catalogo
    ADD CONSTRAINT catalogo_pkey PRIMARY KEY (codigo_item);


--
-- Name: categorias categorias_codigo_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.categorias
    ADD CONSTRAINT categorias_codigo_key UNIQUE (codigo);


--
-- Name: categorias categorias_nombre_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.categorias
    ADD CONSTRAINT categorias_nombre_key UNIQUE (nombre);


--
-- Name: categorias categorias_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.categorias
    ADD CONSTRAINT categorias_pkey PRIMARY KEY (id);


--
-- Name: clientes clientes_ci_nit_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.clientes
    ADD CONSTRAINT clientes_ci_nit_key UNIQUE (ci_nit);


--
-- Name: clientes clientes_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.clientes
    ADD CONSTRAINT clientes_pkey PRIMARY KEY (id);


--
-- Name: correlativos correlativos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correlativos
    ADD CONSTRAINT correlativos_pkey PRIMARY KEY (id);


--
-- Name: detalle_pedido detalle_pedido_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalle_pedido
    ADD CONSTRAINT detalle_pedido_pkey PRIMARY KEY (id);


--
-- Name: modulos_menu modulos_menu_codigo_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.modulos_menu
    ADD CONSTRAINT modulos_menu_codigo_key UNIQUE (codigo);


--
-- Name: modulos_menu modulos_menu_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.modulos_menu
    ADD CONSTRAINT modulos_menu_pkey PRIMARY KEY (id);


--
-- Name: pedido_pagos pedido_pagos_codigo_recibo_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pedido_pagos
    ADD CONSTRAINT pedido_pagos_codigo_recibo_key UNIQUE (codigo_recibo);


--
-- Name: pedido_pagos pedido_pagos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pedido_pagos
    ADD CONSTRAINT pedido_pagos_pkey PRIMARY KEY (id);


--
-- Name: pedidos pedidos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pedidos
    ADD CONSTRAINT pedidos_pkey PRIMARY KEY (id_pedido);


--
-- Name: permisos permisos_codigo_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.permisos
    ADD CONSTRAINT permisos_codigo_key UNIQUE (codigo);


--
-- Name: permisos permisos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.permisos
    ADD CONSTRAINT permisos_pkey PRIMARY KEY (id);


--
-- Name: rol_menus rol_menus_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.rol_menus
    ADD CONSTRAINT rol_menus_pkey PRIMARY KEY (rol_id, menu_id);


--
-- Name: rol_permisos rol_permisos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.rol_permisos
    ADD CONSTRAINT rol_permisos_pkey PRIMARY KEY (rol_id, permiso_id);


--
-- Name: roles roles_codigo_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.roles
    ADD CONSTRAINT roles_codigo_key UNIQUE (codigo);


--
-- Name: roles roles_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.roles
    ADD CONSTRAINT roles_pkey PRIMARY KEY (id);


--
-- Name: correlativos uq_correlativos_tipo_anio; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.correlativos
    ADD CONSTRAINT uq_correlativos_tipo_anio UNIQUE (tipo, anio);


--
-- Name: usuario_credenciales usuario_credenciales_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuario_credenciales
    ADD CONSTRAINT usuario_credenciales_pkey PRIMARY KEY (usuario_id);


--
-- Name: usuario_credenciales usuario_credenciales_username_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuario_credenciales
    ADD CONSTRAINT usuario_credenciales_username_key UNIQUE (username);


--
-- Name: usuarios usuarios_ci_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT usuarios_ci_key UNIQUE (ci);


--
-- Name: usuarios usuarios_email_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT usuarios_email_key UNIQUE (email);


--
-- Name: usuarios usuarios_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT usuarios_pkey PRIMARY KEY (id);


--
-- Name: idx_bitacora_pedido_fecha; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_bitacora_pedido_fecha ON public.bitacora USING btree (pedido_id, fecha_hora DESC);


--
-- Name: idx_bitacora_pedido_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_bitacora_pedido_id ON public.bitacora USING btree (pedido_id);


--
-- Name: idx_bitacora_usuario; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_bitacora_usuario ON public.bitacora USING btree (usuario_id);


--
-- Name: idx_credenciales_username; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_credenciales_username ON public.usuario_credenciales USING btree (username);


--
-- Name: idx_detalle_codigo_item; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_detalle_codigo_item ON public.detalle_pedido USING btree (codigo_item);


--
-- Name: idx_detalle_pedido_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_detalle_pedido_id ON public.detalle_pedido USING btree (pedido_id);


--
-- Name: idx_pagos_pedido_fecha; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pagos_pedido_fecha ON public.pedido_pagos USING btree (pedido_id, fecha_pago);


--
-- Name: idx_pagos_usuario_cobro; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pagos_usuario_cobro ON public.pedido_pagos USING btree (usuario_cobro_id);


--
-- Name: idx_pedidos_cliente; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pedidos_cliente ON public.pedidos USING btree (cliente_id);


--
-- Name: idx_pedidos_entrega; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pedidos_entrega ON public.pedidos USING btree (fecha_entrega_comprometida);


--
-- Name: idx_pedidos_estado_fecha; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pedidos_estado_fecha ON public.pedidos USING btree (estado_actual, fecha_ingreso);


--
-- Name: idx_pedidos_estado_pago; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pedidos_estado_pago ON public.pedidos USING btree (estado_pago);


--
-- Name: idx_pedidos_vendedor; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_pedidos_vendedor ON public.pedidos USING btree (usuario_vendedor_id, fecha_ingreso DESC);


--
-- Name: idx_usuarios_rol; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_usuarios_rol ON public.usuarios USING btree (rol_id);


--
-- Name: vw_reporte_general_pedidos _RETURN; Type: RULE; Schema: public; Owner: -
--

CREATE OR REPLACE VIEW public.vw_reporte_general_pedidos AS
 SELECT p.id_pedido,
    p.tipo_documento,
    p.fecha_ingreso,
    p.fecha_entrega_comprometida,
    p.fecha_entrega_real,
        CASE
            WHEN (((p.estado_actual)::text = 'ENTREGADO'::text) AND ((p.fecha_entrega_real)::date <= p.fecha_entrega_comprometida)) THEN 'A TIEMPO'::text
            WHEN (((p.estado_actual)::text = 'ENTREGADO'::text) AND ((p.fecha_entrega_real)::date > p.fecha_entrega_comprometida)) THEN 'ENTREGADO CON RETRASO'::text
            WHEN (((p.estado_actual)::text <> ALL ((ARRAY['ENTREGADO'::character varying, 'ANULADO'::character varying])::text[])) AND (CURRENT_DATE > p.fecha_entrega_comprometida)) THEN 'ATRASADO EN PLANTA'::text
            ELSE 'EN PLAZO'::text
        END AS indicador_cumplimiento,
    p.estado_actual,
    p.prioridad,
    p.nombre_cliente_snapshot AS cliente,
    p.ci_nit_snapshot AS ci_nit,
    p.celular_cliente_snapshot AS celular,
    u.nombre_completo AS vendedor,
    p.con_factura,
    COALESCE(sum(dp.cantidad), (0)::bigint) AS total_unidades,
    COALESCE(sum(dp.area_total), (0)::numeric) AS total_m2,
    p.total_pedido,
    COALESCE(sum((dp.costo_unitario_snapshot * (dp.cantidad)::numeric)), (0)::numeric) AS costo_estimado_total,
    (p.total_pedido - COALESCE(sum((dp.costo_unitario_snapshot * (dp.cantidad)::numeric)), (0)::numeric)) AS margen_bruto_estimado,
    p.total_pagado,
    p.saldo_pendiente,
    p.estado_pago
   FROM ((public.pedidos p
     JOIN public.usuarios u ON ((p.usuario_vendedor_id = u.id)))
     LEFT JOIN public.detalle_pedido dp ON (((p.id_pedido)::text = (dp.pedido_id)::text)))
  GROUP BY p.id_pedido, u.nombre_completo;


--
-- Name: pedidos trg_fechas_hito_pedido; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_fechas_hito_pedido BEFORE UPDATE ON public.pedidos FOR EACH ROW EXECUTE FUNCTION public.fn_fechas_hito_pedido();


--
-- Name: pedido_pagos trg_sync_pagos_pedido; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_sync_pagos_pedido AFTER INSERT OR DELETE OR UPDATE ON public.pedido_pagos FOR EACH ROW EXECUTE FUNCTION public.fn_actualizar_saldo_pedido();


--
-- Name: bitacora bitacora_pedido_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bitacora
    ADD CONSTRAINT bitacora_pedido_id_fkey FOREIGN KEY (pedido_id) REFERENCES public.pedidos(id_pedido) ON DELETE CASCADE;


--
-- Name: bitacora bitacora_usuario_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bitacora
    ADD CONSTRAINT bitacora_usuario_id_fkey FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id);


--
-- Name: catalogo catalogo_categoria_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.catalogo
    ADD CONSTRAINT catalogo_categoria_id_fkey FOREIGN KEY (categoria_id) REFERENCES public.categorias(id);


--
-- Name: detalle_pedido detalle_pedido_codigo_item_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalle_pedido
    ADD CONSTRAINT detalle_pedido_codigo_item_fkey FOREIGN KEY (codigo_item) REFERENCES public.catalogo(codigo_item);


--
-- Name: detalle_pedido detalle_pedido_pedido_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.detalle_pedido
    ADD CONSTRAINT detalle_pedido_pedido_id_fkey FOREIGN KEY (pedido_id) REFERENCES public.pedidos(id_pedido) ON DELETE CASCADE;


--
-- Name: modulos_menu modulos_menu_padre_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.modulos_menu
    ADD CONSTRAINT modulos_menu_padre_id_fkey FOREIGN KEY (padre_id) REFERENCES public.modulos_menu(id) ON DELETE CASCADE;


--
-- Name: pedido_pagos pedido_pagos_pedido_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pedido_pagos
    ADD CONSTRAINT pedido_pagos_pedido_id_fkey FOREIGN KEY (pedido_id) REFERENCES public.pedidos(id_pedido) ON DELETE RESTRICT;


--
-- Name: pedido_pagos pedido_pagos_usuario_cobro_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pedido_pagos
    ADD CONSTRAINT pedido_pagos_usuario_cobro_id_fkey FOREIGN KEY (usuario_cobro_id) REFERENCES public.usuarios(id);


--
-- Name: pedidos pedidos_cliente_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pedidos
    ADD CONSTRAINT pedidos_cliente_id_fkey FOREIGN KEY (cliente_id) REFERENCES public.clientes(id);


--
-- Name: pedidos pedidos_usuario_vendedor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.pedidos
    ADD CONSTRAINT pedidos_usuario_vendedor_id_fkey FOREIGN KEY (usuario_vendedor_id) REFERENCES public.usuarios(id);


--
-- Name: rol_menus rol_menus_menu_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.rol_menus
    ADD CONSTRAINT rol_menus_menu_id_fkey FOREIGN KEY (menu_id) REFERENCES public.modulos_menu(id) ON DELETE CASCADE;


--
-- Name: rol_menus rol_menus_rol_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.rol_menus
    ADD CONSTRAINT rol_menus_rol_id_fkey FOREIGN KEY (rol_id) REFERENCES public.roles(id) ON DELETE CASCADE;


--
-- Name: rol_permisos rol_permisos_permiso_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.rol_permisos
    ADD CONSTRAINT rol_permisos_permiso_id_fkey FOREIGN KEY (permiso_id) REFERENCES public.permisos(id) ON DELETE CASCADE;


--
-- Name: rol_permisos rol_permisos_rol_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.rol_permisos
    ADD CONSTRAINT rol_permisos_rol_id_fkey FOREIGN KEY (rol_id) REFERENCES public.roles(id) ON DELETE CASCADE;


--
-- Name: usuario_credenciales usuario_credenciales_usuario_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuario_credenciales
    ADD CONSTRAINT usuario_credenciales_usuario_id_fkey FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id) ON DELETE CASCADE;


--
-- Name: usuarios usuarios_rol_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT usuarios_rol_id_fkey FOREIGN KEY (rol_id) REFERENCES public.roles(id);


--
-- PostgreSQL database dump complete
--



-- ===== DATOS INICIALES =====
--
-- PostgreSQL database dump
--


-- Dumped from database version 16.15 (Ubuntu 16.15-0ubuntu0.24.04.1)
-- Dumped by pg_dump version 16.15 (Ubuntu 16.15-0ubuntu0.24.04.1)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Data for Name: clientes; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: roles; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.roles (id, codigo, nombre, descripcion, estado, fecha_creacion) VALUES (1, 'ADMIN', 'Administrador General', 'Control total del sistema, reportes financieros y usuarios.', 'ACTIVO', '2026-11-25 04:31:01.488383');
INSERT INTO public.roles (id, codigo, nombre, descripcion, estado, fecha_creacion) VALUES (2, 'VENTAS', 'Ejecutivo de Ventas', 'Registro de clientes, cotizaciones, pedidos y cobros.', 'ACTIVO', '2026-11-25 04:31:01.488383');
INSERT INTO public.roles (id, codigo, nombre, descripcion, estado, fecha_creacion) VALUES (3, 'JEFE_PLANTA', 'Jefe de Producción', 'Gestión de taller, etapas de fabricación y control de calidad.', 'ACTIVO', '2026-11-25 04:31:01.488383');
INSERT INTO public.roles (id, codigo, nombre, descripcion, estado, fecha_creacion) VALUES (4, 'INVENTARIO', 'Encargado de Depósito', 'Administración de catálogo, materiales y entregas.', 'ACTIVO', '2026-11-25 04:31:01.488383');


--
-- Data for Name: usuarios; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.usuarios (id, ci, nombres, apellido_paterno, apellido_materno, nombre_completo, email, telefono, rol_id, area_asignada, estado, fecha_creacion, fecha_actualizacion) VALUES (1, '7123456', 'Gabriel', 'Pizarro', 'Pizarro', 'Lic. Gabriel Pizarro', 'gpizarro@globaports.bo', '72980001', 1, 'Gerencia General', 'ACTIVO', '2026-11-25 04:31:01.488383', '2026-11-25 04:31:01.488383');


--
-- Data for Name: pedidos; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: bitacora; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: categorias; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.categorias (id, codigo, nombre, descripcion, unidad_cobro, requiere_fabricacion, estado, tarifa_solo_hoja, tarifa_barniz_urbano, tarifa_barniz_rural, tarifa_instal_urbano, tarifa_instal_rural) VALUES (1, 'PLACA', 'Puertas de Placa', 'Puertas prensadas de interior', 'm2', true, 'ACTIVO', 300.00, 350.00, 350.00, 100.00, 130.00);
INSERT INTO public.categorias (id, codigo, nombre, descripcion, unidad_cobro, requiere_fabricacion, estado, tarifa_solo_hoja, tarifa_barniz_urbano, tarifa_barniz_rural, tarifa_instal_urbano, tarifa_instal_rural) VALUES (2, 'P_MACIZA', 'Puertas Macizas', 'Puertas en madera maciza', 'm2', true, 'ACTIVO', 300.00, 350.00, 350.00, 100.00, 130.00);
INSERT INTO public.categorias (id, codigo, nombre, descripcion, unidad_cobro, requiere_fabricacion, estado, tarifa_solo_hoja, tarifa_barniz_urbano, tarifa_barniz_rural, tarifa_instal_urbano, tarifa_instal_rural) VALUES (8, 'P_MACIZA_B', 'Puertas Macizas B', 'Puertas macizas linea B', 'm2', true, 'ACTIVO', 0.00, 0.00, 0.00, 0.00, 0.00);
INSERT INTO public.categorias (id, codigo, nombre, descripcion, unidad_cobro, requiere_fabricacion, estado, tarifa_solo_hoja, tarifa_barniz_urbano, tarifa_barniz_rural, tarifa_instal_urbano, tarifa_instal_rural) VALUES (3, 'MADERA', 'Puertas de Madera Natural', 'Puertas tablereadas', 'm2', true, 'ACTIVO', 300.00, 350.00, 350.00, 100.00, 130.00);
INSERT INTO public.categorias (id, codigo, nombre, descripcion, unidad_cobro, requiere_fabricacion, estado, tarifa_solo_hoja, tarifa_barniz_urbano, tarifa_barniz_rural, tarifa_instal_urbano, tarifa_instal_rural) VALUES (10, 'VIDRIERAS', 'Vidrieras', 'Puertas vidriera', 'm2', true, 'ACTIVO', 300.00, 0.00, 0.00, 0.00, 0.00);
INSERT INTO public.categorias (id, codigo, nombre, descripcion, unidad_cobro, requiere_fabricacion, estado, tarifa_solo_hoja, tarifa_barniz_urbano, tarifa_barniz_rural, tarifa_instal_urbano, tarifa_instal_rural) VALUES (11, 'VENTANA', 'Ventanas', 'Ventanas de madera', 'm2', true, 'ACTIVO', 300.00, 0.00, 0.00, 0.00, 0.00);
INSERT INTO public.categorias (id, codigo, nombre, descripcion, unidad_cobro, requiere_fabricacion, estado, tarifa_solo_hoja, tarifa_barniz_urbano, tarifa_barniz_rural, tarifa_instal_urbano, tarifa_instal_rural) VALUES (4, 'MARCO', 'Marcos de Madera', 'Marcos estandar, semicajon y cajon', 'ml', true, 'ACTIVO', 0.00, 100.00, 120.00, 80.00, 100.00);
INSERT INTO public.categorias (id, codigo, nombre, descripcion, unidad_cobro, requiere_fabricacion, estado, tarifa_solo_hoja, tarifa_barniz_urbano, tarifa_barniz_rural, tarifa_instal_urbano, tarifa_instal_rural) VALUES (5, 'CUBREJUNTA', 'Cubrejuntas', 'Tapajuntas de 6 cm y 9 cm', 'ml', false, 'ACTIVO', 0.00, 0.00, 0.00, 11.00, 17.00);
INSERT INTO public.categorias (id, codigo, nombre, descripcion, unidad_cobro, requiere_fabricacion, estado, tarifa_solo_hoja, tarifa_barniz_urbano, tarifa_barniz_rural, tarifa_instal_urbano, tarifa_instal_rural) VALUES (14, 'ZOCALO', 'Zocalos', 'Zocalo estandar', 'ml', false, 'ACTIVO', 0.00, 0.00, 0.00, 0.00, 0.00);


--
-- Data for Name: catalogo; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('PLA-E', 1, 'Puerta y marco estándar', 'PLACA Puerta y marco estándar', NULL, 0.00, 750.00, 847.50, 0.00, 0.00, 4, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('PLA-S', 1, 'Puerta y marco semicajón', 'PLACA Puerta y marco semicajón', NULL, 0.00, 830.00, 937.90, 0.00, 0.00, 5, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('PLA-C', 1, 'Puerta y marco cajón', 'PLACA Puerta y marco cajón', NULL, 0.00, 930.00, 1050.90, 0.00, 0.00, 5, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MAC-E', 2, 'Puerta y marco estándar', 'P_MACIZA Puerta y marco estándar', NULL, 0.00, 950.00, 1073.50, 0.00, 0.00, 8, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MAC-S', 2, 'Puerta y marco semicajón', 'P_MACIZA Puerta y marco semicajón', NULL, 0.00, 1100.00, 1243.00, 0.00, 0.00, 8, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MAC-C', 2, 'Puerta y marco cajón', 'P_MACIZA Puerta y marco cajón', NULL, 0.00, 1150.00, 1299.50, 0.00, 0.00, 8, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MAC-ED', 2, 'Puerta y marco estándar Doble Cara', 'P_MACIZA Puerta y marco estándar Doble Cara', NULL, 0.00, 1150.00, 1299.50, 0.00, 0.00, 8, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MAC-SD', 2, 'Puerta y marco semicajón Doble Cara', 'P_MACIZA Puerta y marco semicajón Doble Cara', NULL, 0.00, 1300.00, 1469.00, 0.00, 0.00, 8, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MAC-CD', 2, 'Puerta y marco cajón Doble Cara', 'P_MACIZA Puerta y marco cajón Doble Cara', NULL, 0.00, 1350.00, 1525.50, 0.00, 0.00, 8, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MCB-E', 8, 'Puerta y marco estándar', 'P_MACIZA_B Puerta y marco estándar', NULL, 0.00, 630.00, 711.90, 0.00, 0.00, 8, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MCB-S', 8, 'Puerta y marco semicajón', 'P_MACIZA_B Puerta y marco semicajón', NULL, 0.00, 660.00, 745.80, 0.00, 0.00, 8, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MCB-C', 8, 'Puerta y marco cajón', 'P_MACIZA_B Puerta y marco cajón', NULL, 0.00, 690.00, 779.70, 0.00, 0.00, 8, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MCB-ED', 8, 'Puerta y marco estándar Doble Cara', 'P_MACIZA_B Puerta y marco estándar Doble Cara', NULL, 0.00, 750.00, 847.50, 0.00, 0.00, 8, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MCB-SD', 8, 'Puerta y marco semicajón Doble Cara', 'P_MACIZA_B Puerta y marco semicajón Doble Cara', NULL, 0.00, 780.00, 881.40, 0.00, 0.00, 8, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MCB-CD', 8, 'Puerta y marco cajón Doble Cara', 'P_MACIZA_B Puerta y marco cajón Doble Cara', NULL, 0.00, 810.00, 915.30, 0.00, 0.00, 8, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MAD-E', 3, 'Puerta y marco estándar', 'MADERA Puerta y marco estándar', NULL, 0.00, 925.00, 1045.25, 0.00, 0.00, 6, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MAD-S', 3, 'Puerta y marco semicajón', 'MADERA Puerta y marco semicajón', NULL, 0.00, 1025.00, 1158.25, 0.00, 0.00, 6, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MAD-C', 3, 'Puerta y marco cajón (personalizado)', 'MADERA Puerta y marco cajón (personalizado)', NULL, 0.00, 1125.00, 1271.25, 0.00, 0.00, 6, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('VID-E', 10, 'Puerta y marco estándar', 'VIDRIERAS Puerta y marco estándar', NULL, 0.00, 675.00, 762.75, 0.00, 0.00, 6, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('VID-S', 10, 'Puerta y marco semicajón', 'VIDRIERAS Puerta y marco semicajón', NULL, 0.00, 775.00, 875.75, 0.00, 0.00, 6, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('VID-C', 10, 'Puerta y marco cajón (personalizado)', 'VIDRIERAS Puerta y marco cajón (personalizado)', NULL, 0.00, 875.00, 988.75, 0.00, 0.00, 6, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('VEN-E', 11, 'Estándar', 'VENTANA Estándar', NULL, 0.00, 675.00, 762.75, 0.00, 0.00, 4, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('VEN-S', 11, 'Semicajon', 'VENTANA Semicajon', NULL, 0.00, 765.00, 864.45, 0.00, 0.00, 4, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('VEN-C', 11, 'Cajón', 'VENTANA Cajón', NULL, 0.00, 825.00, 932.25, 0.00, 0.00, 4, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MEA', 4, 'Marco Estándar', 'MARCO Marco Estándar', NULL, 0.00, 110.00, 124.30, 0.00, 0.00, 2, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MSA', 4, 'Marco Semicajón', 'MARCO Marco Semicajón', NULL, 0.00, 180.00, 203.40, 0.00, 0.00, 2, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('MCA', 4, 'Marco Cajón', 'MARCO Marco Cajón', NULL, 0.00, 260.00, 293.80, 0.00, 0.00, 2, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('CUB-6', 5, 'DE 6 cm.', 'CUBREJUNTA DE 6 cm.', NULL, 0.00, 40.00, 45.20, 0.00, 0.00, 1, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('CUB-9', 5, 'DE 9 cm.', 'CUBREJUNTA DE 9 cm.', NULL, 0.00, 60.00, 67.80, 0.00, 0.00, 1, 'ACTIVO', '2026-11-25 04:31:01.71976');
INSERT INTO public.catalogo (codigo_item, categoria_id, especificacion, descripcion_completa, material_principal, costo_produccion_est, precio_base, precio_con_factura, precio_barnizado_unit, precio_instalacion_unit, tiempo_est_prod_dias, estado, fecha_actualizacion) VALUES ('ZOC-E', 14, 'Estándar', 'ZOCALO Estándar', NULL, 0.00, 65.00, 73.45, 0.00, 0.00, 1, 'ACTIVO', '2026-11-25 04:31:01.71976');


--
-- Data for Name: correlativos; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: detalle_pedido; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: modulos_menu; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.modulos_menu (id, codigo, etiqueta, ruta_frontend, icono, padre_id, orden, estado) VALUES (1, 'MENU_DASHBOARD', 'Dashboard', '/dashboard', 'bi-speedometer2', NULL, 1, 'ACTIVO');
INSERT INTO public.modulos_menu (id, codigo, etiqueta, ruta_frontend, icono, padre_id, orden, estado) VALUES (2, 'MENU_PEDIDOS', 'Pedidos y Cotizaciones', '/pedidos', 'bi-receipt', NULL, 2, 'ACTIVO');
INSERT INTO public.modulos_menu (id, codigo, etiqueta, ruta_frontend, icono, padre_id, orden, estado) VALUES (3, 'MENU_PRODUCCION', 'Cola de Producción', '/produccion', 'bi-hammer', NULL, 3, 'ACTIVO');
INSERT INTO public.modulos_menu (id, codigo, etiqueta, ruta_frontend, icono, padre_id, orden, estado) VALUES (4, 'MENU_CAJA', 'Pagos y Caja', '/pagos', 'bi-cash-coin', NULL, 4, 'ACTIVO');
INSERT INTO public.modulos_menu (id, codigo, etiqueta, ruta_frontend, icono, padre_id, orden, estado) VALUES (5, 'MENU_CLIENTES', 'Clientes', '/clientes', 'bi-people', NULL, 5, 'ACTIVO');
INSERT INTO public.modulos_menu (id, codigo, etiqueta, ruta_frontend, icono, padre_id, orden, estado) VALUES (6, 'MENU_CATALOGO', 'Catálogo y Precios', '/catalogo', 'bi-door-open', NULL, 6, 'ACTIVO');
INSERT INTO public.modulos_menu (id, codigo, etiqueta, ruta_frontend, icono, padre_id, orden, estado) VALUES (7, 'MENU_REPORTES', 'Reportes Gerenciales', '/reportes', 'bi-bar-chart-line', NULL, 7, 'ACTIVO');
INSERT INTO public.modulos_menu (id, codigo, etiqueta, ruta_frontend, icono, padre_id, orden, estado) VALUES (8, 'MENU_BITACORA', 'Auditoría', '/auditoria', 'bi-shield-check', NULL, 8, 'ACTIVO');
INSERT INTO public.modulos_menu (id, codigo, etiqueta, ruta_frontend, icono, padre_id, orden, estado) VALUES (9, 'MENU_USUARIOS', 'Usuarios y Roles', '/usuarios', 'bi-person-gear', NULL, 9, 'ACTIVO');


--
-- Data for Name: pedido_pagos; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: permisos; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (1, 'PEDIDO_VER_TODOS', 'PEDIDOS', 'Ver todos los pedidos');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (2, 'PEDIDO_VER_PROPIOS', 'PEDIDOS', 'Ver pedidos propios');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (3, 'PEDIDO_CREAR', 'PEDIDOS', 'Crear cotizaciones y pedidos');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (4, 'PEDIDO_EDITAR_INGRESO', 'PEDIDOS', 'Editar pedidos en estado INGRESO');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (5, 'PEDIDO_ESTADO_PRODUCCION', 'PEDIDOS', 'Pasar pedido a EN_PRODUCCION');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (6, 'PEDIDO_ESTADO_CALIDAD', 'PEDIDOS', 'Pasar pedido a CONTROL_CALIDAD y LISTO_ENTREGA');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (7, 'PEDIDO_ESTADO_ENTREGADO', 'PEDIDOS', 'Marcar pedido como ENTREGADO');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (8, 'PEDIDO_ANULAR', 'PEDIDOS', 'Anular pedidos');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (9, 'PRODUCCION_GESTIONAR_ETAPAS', 'PRODUCCION', 'Actualizar avance por etapa en planta');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (10, 'PAGO_REGISTRAR', 'FINANZAS', 'Registrar adelantos y abonos parciales');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (11, 'PAGO_ANULAR', 'FINANZAS', 'Anular recibos de pago');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (12, 'CLIENTE_GESTIONAR', 'CLIENTES', 'Crear y editar clientes');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (13, 'CATALOGO_VER', 'CATALOGO', 'Ver catálogo');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (14, 'CATALOGO_EDITAR', 'CATALOGO', 'Editar precios y productos');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (15, 'REPORTE_VER', 'REPORTES', 'Acceder a reportes ejecutivos');
INSERT INTO public.permisos (id, codigo, modulo, descripcion) VALUES (16, 'USUARIO_GESTIONAR', 'SEGURIDAD', 'Administrar usuarios y roles');


--
-- Data for Name: rol_menus; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (1, 1);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (1, 2);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (1, 3);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (1, 4);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (1, 5);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (1, 6);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (1, 7);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (1, 8);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (1, 9);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (2, 1);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (2, 2);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (2, 4);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (2, 5);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (2, 6);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (3, 1);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (3, 2);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (3, 3);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (3, 6);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (4, 3);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (4, 6);
INSERT INTO public.rol_menus (rol_id, menu_id) VALUES (4, 7);


--
-- Data for Name: rol_permisos; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 1);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 2);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 3);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 4);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 5);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 6);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 7);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 8);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 9);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 10);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 11);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 12);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 13);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 14);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 15);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (1, 16);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (2, 2);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (2, 3);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (2, 4);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (2, 7);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (2, 10);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (2, 12);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (2, 13);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (3, 1);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (3, 5);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (3, 6);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (3, 9);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (3, 13);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (4, 1);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (4, 13);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (4, 14);
INSERT INTO public.rol_permisos (rol_id, permiso_id) VALUES (4, 15);


--
-- Data for Name: usuario_credenciales; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.usuario_credenciales (usuario_id, username, password_hash, debe_cambiar_password, intentos_fallidos, bloqueado_hasta, ultimo_acceso, fecha_cambio_password) VALUES (1, 'gpizarro', '$2b$12$xDXVd6JD5OU6MzuvmICUBOA5I4rLl/5eTUqU6eNhB/D2nxqHs2Eu.', false, 0, NULL, NULL, '2026-11-25 04:31:01.488383');


--
-- Name: bitacora_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.bitacora_id_seq', 33, true);


--
-- Name: categorias_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.categorias_id_seq', 33, true);


--
-- Name: clientes_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.clientes_id_seq', 33, true);


--
-- Name: correlativos_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.correlativos_id_seq', 33, true);


--
-- Name: detalle_pedido_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.detalle_pedido_id_seq', 33, true);


--
-- Name: modulos_menu_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.modulos_menu_id_seq', 33, true);


--
-- Name: pedido_pagos_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.pedido_pagos_id_seq', 33, true);


--
-- Name: permisos_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.permisos_id_seq', 33, true);


--
-- Name: roles_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.roles_id_seq', 33, true);


--
-- Name: usuarios_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.usuarios_id_seq', 66, true);


--
-- PostgreSQL database dump complete
--


