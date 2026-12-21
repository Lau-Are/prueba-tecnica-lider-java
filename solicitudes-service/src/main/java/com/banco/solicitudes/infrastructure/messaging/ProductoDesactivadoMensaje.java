package com.banco.solicitudes.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

public record ProductoDesactivadoMensaje(UUID eventId, String codigoProducto, Instant fecha) {
}
