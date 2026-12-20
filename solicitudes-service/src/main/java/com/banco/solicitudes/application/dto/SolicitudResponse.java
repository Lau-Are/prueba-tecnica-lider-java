package com.banco.solicitudes.application.dto;

import com.banco.solicitudes.domain.model.EstadoSolicitud;
import com.banco.solicitudes.domain.model.Moneda;
import com.banco.solicitudes.domain.model.Solicitud;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SolicitudResponse(
        UUID id,
        String documentoCliente,
        String codigoProducto,
        BigDecimal montoInicial,
        Moneda moneda,
        EstadoSolicitud estado,
        String motivoRechazo,
        Instant fechaCreacion,
        Instant fechaActualizacion
) {
    public static SolicitudResponse de(Solicitud s) {
        return new SolicitudResponse(s.getId(), s.getDocumentoCliente(), s.getCodigoProducto(),
                s.getMontoInicial(), s.getMoneda(), s.getEstado(), s.getMotivoRechazo(),
                s.getFechaCreacion(), s.getFechaActualizacion());
    }
}
