package com.banco.solicitudes.infrastructure.messaging;

/** Mensaje que nunca se podrá procesar (JSON roto, campos faltantes): va directo a la DLT, sin reintentos. */
public class MensajeInvalidoException extends RuntimeException {
    public MensajeInvalidoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
