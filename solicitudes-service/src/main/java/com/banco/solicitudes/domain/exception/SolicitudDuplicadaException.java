package com.banco.solicitudes.domain.exception;

public class SolicitudDuplicadaException extends RuntimeException {

    public SolicitudDuplicadaException(String documento, String codigoProducto) {
        super("El cliente " + documento + " ya tiene una solicitud pendiente del producto " + codigoProducto);
    }
}
