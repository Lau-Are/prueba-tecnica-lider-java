package com.banco.solicitudes.application.port;

import com.banco.solicitudes.domain.model.ProductoInfo;

import java.util.Optional;

public interface ProductoClient {

    Optional<ProductoInfo> consultar(String codigoProducto);
}
