package com.banco.solicitudes.domain.exception;

/** HTTP 409: la operación no aplica al estado actual de la solicitud. */
public class EstadoInvalidoException extends RuntimeException {
    public EstadoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
