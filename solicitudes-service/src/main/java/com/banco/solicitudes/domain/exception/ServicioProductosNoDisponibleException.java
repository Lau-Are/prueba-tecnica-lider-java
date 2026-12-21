package com.banco.solicitudes.domain.exception;

public class ServicioProductosNoDisponibleException extends RuntimeException {

    public ServicioProductosNoDisponibleException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
