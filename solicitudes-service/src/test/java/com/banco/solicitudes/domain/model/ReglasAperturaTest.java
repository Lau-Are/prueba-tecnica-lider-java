package com.banco.solicitudes.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ReglasAperturaTest {

    private static final ProductoInfo CDT_COP =
            new ProductoInfo("CDT-1", "ACTIVO", Moneda.COP, new BigDecimal("1000"));

    @Test
    void pasaSiTodoCumple() {
        assertThat(ReglasApertura.motivoRechazo(Optional.of(CDT_COP), new BigDecimal("1000"), Moneda.COP)).isEmpty();
    }

    @Test
    void rechazaSiNoExiste() {
        assertThat(ReglasApertura.motivoRechazo(Optional.empty(), BigDecimal.TEN, Moneda.COP))
                .contains(ReglasApertura.PRODUCTO_NO_EXISTE);
    }

    @Test
    void rechazaSiEstaInactivo() {
        var inactivo = new ProductoInfo("CDT-1", "INACTIVO", Moneda.COP, BigDecimal.ZERO);
        assertThat(ReglasApertura.motivoRechazo(Optional.of(inactivo), BigDecimal.TEN, Moneda.COP))
                .contains(ReglasApertura.PRODUCTO_INACTIVO);
    }

    @Test
    void rechazaSiLaMonedaNoCoincide() {
        assertThat(ReglasApertura.motivoRechazo(Optional.of(CDT_COP), new BigDecimal("5000"), Moneda.USD))
                .hasValueSatisfying(m -> assertThat(m).contains("moneda"));
    }

    @Test
    void rechazaSiNoCubreElMinimo() {
        assertThat(ReglasApertura.motivoRechazo(Optional.of(CDT_COP), new BigDecimal("999.99"), Moneda.COP))
                .hasValueSatisfying(m -> assertThat(m).contains("monto mínimo"));
    }
}
