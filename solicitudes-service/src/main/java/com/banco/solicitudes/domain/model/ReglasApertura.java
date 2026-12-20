package com.banco.solicitudes.domain.model;

import java.math.BigDecimal;
import java.util.Optional;

/** Reglas para abrir un producto. Función pura: fácil de probar y de explicar. */
public final class ReglasApertura {

    public static final String PRODUCTO_NO_EXISTE = "producto no existe";
    public static final String PRODUCTO_INACTIVO = "producto inactivo";
    public static final String PRODUCTO_DESACTIVADO = "producto desactivado";

    private ReglasApertura() {
    }

    /** @return el motivo de rechazo, o vacío si la solicitud puede quedar pendiente. */
    public static Optional<String> motivoRechazo(Optional<ProductoInfo> productoOpt, BigDecimal monto, Moneda moneda) {
        if (productoOpt.isEmpty()) {
            return Optional.of(PRODUCTO_NO_EXISTE);
        }
        ProductoInfo producto = productoOpt.get();
        if (!producto.activo()) {
            return Optional.of(PRODUCTO_INACTIVO);
        }
        if (producto.moneda() != moneda) {
            return Optional.of("la moneda de la solicitud (" + moneda
                    + ") no coincide con la del producto (" + producto.moneda() + ")");
        }
        if (monto.compareTo(producto.montoMinimo()) < 0) {
            return Optional.of("el monto inicial no cubre el monto mínimo de apertura ("
                    + producto.montoMinimo().toPlainString() + " " + producto.moneda() + ")");
        }
        return Optional.empty();
    }
}
