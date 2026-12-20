package com.banco.productos.domain.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Evento de dominio. Viaja por Kafka en JSON; eventId permite que el consumidor
 * sea idempotente (si llega dos veces, la segunda se ignora).
 */
public record ProductoDesactivadoEvent(UUID eventId, String codigoProducto, Instant fecha) {

    public static ProductoDesactivadoEvent de(String codigoProducto) {
        return new ProductoDesactivadoEvent(UUID.randomUUID(), codigoProducto, Instant.now());
    }
}
