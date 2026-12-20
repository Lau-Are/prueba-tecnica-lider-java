package com.banco.solicitudes.domain.model;

import java.math.BigDecimal;

/**
 * Vista mínima del producto que necesita este microservicio (anti-corruption layer):
 * solo los campos que usamos, para no acoplarnos a todo el contrato del otro servicio.
 */
public record ProductoInfo(String codigo, String estado, Moneda moneda, BigDecimal montoMinimo) {

    public boolean activo() {
        return "ACTIVO".equals(estado);
    }
}
