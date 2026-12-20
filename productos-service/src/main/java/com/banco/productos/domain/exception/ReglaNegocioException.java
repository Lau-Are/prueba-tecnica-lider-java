package com.banco.productos.domain.exception;

/** Los datos son válidos en formato pero violan una regla del negocio (HTTP 422). */
public class ReglaNegocioException extends RuntimeException {
    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
