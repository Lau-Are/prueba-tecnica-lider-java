package com.banco.solicitudes.domain.exception;

import java.util.UUID;

public class SolicitudNoEncontradaException extends RuntimeException {

    public SolicitudNoEncontradaException(UUID id) {
        super("No existe la solicitud " + id);
    }
}
