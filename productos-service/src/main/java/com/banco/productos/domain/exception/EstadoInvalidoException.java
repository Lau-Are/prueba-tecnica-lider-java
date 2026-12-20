package com.banco.productos.domain.exception;

/** La operación no es posible en el estado actual del recurso (HTTP 409). */
public class EstadoInvalidoException extends RuntimeException {
    public EstadoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
