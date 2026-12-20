-- Productos de ejemplo para probar la solución apenas se levanta
INSERT INTO producto (codigo, nombre, tipo, descripcion, tasa_interes, monto_minimo, moneda, estado,
                      fecha_creacion, fecha_actualizacion)
VALUES ('AHO-001', 'Cuenta de ahorros clásica', 'CUENTA_AHORROS', 'Cuenta de ahorros sin cuota de manejo',
        1.50, 0, 'COP', 'ACTIVO', now(), now()),
       ('AHO-USD-01', 'Cuenta de ahorros en dólares', 'CUENTA_AHORROS', 'Ahorro en USD',
        0.75, 100, 'USD', 'ACTIVO', now(), now()),
       ('CDT-360', 'CDT 360 días', 'CDT', 'Certificado de depósito a término fijo de un año',
        11.20, 1000000, 'COP', 'ACTIVO', now(), now()),
       ('TC-ORO', 'Tarjeta de crédito Oro', 'TARJETA_CREDITO', 'Tarjeta con cupo rotativo',
        28.50, 0, 'COP', 'ACTIVO', now(), now()),
       ('CC-PYME', 'Cuenta corriente empresarial', 'CUENTA_CORRIENTE', 'Producto descontinuado',
        0.10, 500000, 'COP', 'INACTIVO', now(), now());
