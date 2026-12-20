package com.banco.solicitudes.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

/** Contrato del mensaje Kafka publicado por productos-service. */
public record ProductoDesactivadoMensaje(UUID eventId, String codigoProducto, Instant fecha) {
}
