package com.banco.solicitudes.domain.exception;

/** HTTP 409: el cliente ya tiene una solicitud pendiente de ese producto. */
public class SolicitudDuplicadaException extends RuntimeException {
    public SolicitudDuplicadaException(String documento, String codigoProducto) {
        super("El cliente " + documento + " ya tiene una solicitud pendiente del producto " + codigoProducto);
    }
}
