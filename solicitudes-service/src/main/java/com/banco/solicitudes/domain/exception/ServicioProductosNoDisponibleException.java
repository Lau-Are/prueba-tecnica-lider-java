package com.banco.solicitudes.domain.exception;

/**
 * HTTP 503: no se pudo validar contra el microservicio de productos.
 * Nada se guarda ni se aprueba; el cliente recibe un mensaje claro para reintentar.
 */
public class ServicioProductosNoDisponibleException extends RuntimeException {
    public ServicioProductosNoDisponibleException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
