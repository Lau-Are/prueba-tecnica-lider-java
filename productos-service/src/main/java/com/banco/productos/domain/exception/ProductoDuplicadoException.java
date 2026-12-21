package com.banco.productos.domain.exception;

public class ProductoDuplicadoException extends RuntimeException {

    public ProductoDuplicadoException(String codigo) {
        super("Ya existe un producto con el código " + codigo);
    }
}
