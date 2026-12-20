CREATE TABLE producto (
    id                  BIGSERIAL       PRIMARY KEY,
    codigo              VARCHAR(30)     NOT NULL,
    nombre              VARCHAR(120)    NOT NULL,
    tipo                VARCHAR(30)     NOT NULL,
    descripcion         VARCHAR(500),
    tasa_interes        NUMERIC(5, 2)   NOT NULL,
    monto_minimo        NUMERIC(19, 2)  NOT NULL,
    moneda              VARCHAR(3)      NOT NULL,
    estado              VARCHAR(10)     NOT NULL,
    fecha_creacion      TIMESTAMPTZ     NOT NULL,
    fecha_actualizacion TIMESTAMPTZ     NOT NULL,
    version             BIGINT          NOT NULL DEFAULT 0,
    CONSTRAINT uk_producto_codigo UNIQUE (codigo),
    CONSTRAINT ck_producto_tipo CHECK (tipo IN ('CUENTA_AHORROS', 'CUENTA_CORRIENTE', 'CDT',
                                                'TARJETA_CREDITO', 'CREDITO_CONSUMO')),
    CONSTRAINT ck_producto_moneda CHECK (moneda IN ('COP', 'USD')),
    CONSTRAINT ck_producto_estado CHECK (estado IN ('ACTIVO', 'INACTIVO')),
    CONSTRAINT ck_producto_tasa CHECK (tasa_interes >= 0 AND tasa_interes <= 100),
    CONSTRAINT ck_producto_monto CHECK (monto_minimo >= 0),
    -- Defensa en profundidad: la regla de USD también la garantiza la base de datos
    CONSTRAINT ck_producto_usd CHECK (moneda = 'COP' OR tipo IN ('CUENTA_AHORROS', 'CDT'))
);

-- Índices para los filtros del listado
CREATE INDEX idx_producto_tipo_estado ON producto (tipo, estado);
CREATE INDEX idx_producto_tasa ON producto (tasa_interes);
