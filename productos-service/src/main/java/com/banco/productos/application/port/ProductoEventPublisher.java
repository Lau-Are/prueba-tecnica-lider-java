package com.banco.productos.application.port;

import com.banco.productos.domain.event.ProductoDesactivadoEvent;

/** Puerto de salida: la aplicación no sabe si detrás hay Kafka, RabbitMQ u otra cosa. */
public interface ProductoEventPublisher {

    void publicar(ProductoDesactivadoEvent evento);
}
