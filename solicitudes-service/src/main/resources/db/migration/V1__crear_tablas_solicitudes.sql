CREATE TABLE solicitud (
    id                  UUID            PRIMARY KEY,
    documento_cliente   VARCHAR(20)     NOT NULL,
    codigo_producto     VARCHAR(30)     NOT NULL,   -- referencia lógica al otro servicio (no hay FK entre BDs)
    monto_inicial       NUMERIC(19, 2)  NOT NULL,
    moneda              VARCHAR(3)      NOT NULL,
    estado              VARCHAR(10)     NOT NULL,
    motivo_rechazo      VARCHAR(255),
    fecha_creacion      TIMESTAMPTZ     NOT NULL,
    fecha_actualizacion TIMESTAMPTZ     NOT NULL,
    version             BIGINT          NOT NULL DEFAULT 0,
    CONSTRAINT ck_solicitud_moneda CHECK (moneda IN ('COP', 'USD')),
    CONSTRAINT ck_solicitud_estado CHECK (estado IN ('PENDIENTE', 'APROBADA', 'RECHAZADA')),
    CONSTRAINT ck_solicitud_monto CHECK (monto_inicial >= 0),
    CONSTRAINT ck_solicitud_motivo CHECK (estado <> 'RECHAZADA' OR motivo_rechazo IS NOT NULL)
);

-- Regla: un cliente no puede tener dos solicitudes PENDIENTES del mismo producto.
-- Índice único PARCIAL: solo aplica a las pendientes, así puede tener varias rechazadas o aprobadas.
CREATE UNIQUE INDEX uk_solicitud_pendiente_cliente_producto
    ON solicitud (documento_cliente, codigo_producto)
    WHERE estado = 'PENDIENTE';

-- Listar por cliente y rechazar pendientes por producto (evento de desactivación)
CREATE INDEX idx_solicitud_cliente ON solicitud (documento_cliente, fecha_creacion DESC);
CREATE INDEX idx_solicitud_producto_estado ON solicitud (codigo_producto, estado);

-- Idempotencia del consumidor Kafka
CREATE TABLE evento_procesado (
    event_id        UUID        PRIMARY KEY,
    tipo            VARCHAR(60) NOT NULL,
    fecha_procesado TIMESTAMPTZ NOT NULL
);
