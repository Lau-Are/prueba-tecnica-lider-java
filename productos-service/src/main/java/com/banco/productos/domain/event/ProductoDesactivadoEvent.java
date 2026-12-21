package com.banco.productos.domain.event;

import java.time.Instant;
import java.util.UUID;

public record ProductoDesactivadoEvent(UUID eventId, String codigoProducto, Instant fecha) {

    public static ProductoDesactivadoEvent de(String codigoProducto) {
        return new ProductoDesactivadoEvent(UUID.randomUUID(), codigoProducto, Instant.now());
    }
}
