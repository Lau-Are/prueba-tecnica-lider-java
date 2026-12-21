package com.banco.productos.application.port;

import com.banco.productos.domain.event.ProductoDesactivadoEvent;

public interface ProductoEventPublisher {

    void publicar(ProductoDesactivadoEvent evento);
}
