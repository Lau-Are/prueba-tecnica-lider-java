package com.banco.solicitudes.domain.model;

import java.math.BigDecimal;

public record ProductoInfo(String codigo, String estado, Moneda moneda, BigDecimal montoMinimo) {

    public boolean activo() {
        return "ACTIVO".equals(estado);
    }
}
