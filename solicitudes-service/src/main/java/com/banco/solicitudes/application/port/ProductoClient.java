package com.banco.solicitudes.application.port;

import com.banco.solicitudes.domain.model.ProductoInfo;

import java.util.Optional;

/** Puerto de salida hacia el microservicio de productos. */
public interface ProductoClient {

    /**
     * @return el producto, o vacío si no existe (404).
     * @throws com.banco.solicitudes.domain.exception.ServicioProductosNoDisponibleException
     *         si el servicio no responde (timeout, 5xx o circuito abierto).
     */
    Optional<ProductoInfo> consultar(String codigoProducto);
}
