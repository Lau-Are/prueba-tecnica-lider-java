package com.banco.productos.domain.model;

import com.banco.productos.domain.exception.EstadoInvalidoException;
import com.banco.productos.domain.exception.ReglaNegocioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductoTest {

    private Producto productoValido() {
        return Producto.crear("AHO-1", "Ahorros", TipoProducto.CUENTA_AHORROS, "desc",
                new BigDecimal("1.5"), BigDecimal.ZERO, Moneda.COP);
    }

    @Test
    @DisplayName("Un producto nuevo queda activo")
    void creaActivo() {
        assertThat(productoValido().getEstado()).isEqualTo(EstadoProducto.ACTIVO);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "100.01"})
    @DisplayName("La tasa debe estar entre 0 y 100")
    void rechazaTasaFueraDeRango(String tasa) {
        assertThatThrownBy(() -> Producto.crear("X", "X", TipoProducto.CDT, null,
                new BigDecimal(tasa), BigDecimal.ZERO, Moneda.COP))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("tasa");
    }

    @Test
    @DisplayName("Los límites 0 y 100 sí son válidos")
    void aceptaLimitesDeTasa() {
        Producto.crear("A", "A", TipoProducto.CDT, null, BigDecimal.ZERO, BigDecimal.ZERO, Moneda.COP);
        Producto.crear("B", "B", TipoProducto.CDT, null, new BigDecimal("100"), BigDecimal.ZERO, Moneda.COP);
    }

    @Test
    @DisplayName("El monto mínimo no puede ser negativo")
    void rechazaMontoNegativo() {
        assertThatThrownBy(() -> Producto.crear("X", "X", TipoProducto.CDT, null,
                BigDecimal.ONE, new BigDecimal("-1"), Moneda.COP))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @ParameterizedTest
    @EnumSource(value = TipoProducto.class, names = {"CUENTA_CORRIENTE", "TARJETA_CREDITO", "CREDITO_CONSUMO"})
    @DisplayName("En USD solo se permiten cuentas de ahorros y CDT")
    void rechazaUsdEnTiposNoPermitidos(TipoProducto tipo) {
        assertThatThrownBy(() -> Producto.crear("X", "X", tipo, null, BigDecimal.ONE, BigDecimal.ZERO, Moneda.USD))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("USD");
    }

    @ParameterizedTest
    @EnumSource(value = TipoProducto.class, names = {"CUENTA_AHORROS", "CDT"})
    void aceptaUsdEnAhorrosYCdt(TipoProducto tipo) {
        assertThat(Producto.crear("X", "X", tipo, null, BigDecimal.ONE, BigDecimal.ZERO, Moneda.USD).getMoneda())
                .isEqualTo(Moneda.USD);
    }

    @Test
    @DisplayName("Un producto inactivo no se puede actualizar hasta reactivarlo")
    void noActualizaInactivo() {
        Producto p = productoValido();
        p.desactivar();

        assertThatThrownBy(() -> p.actualizar("Nuevo", TipoProducto.CUENTA_AHORROS, null,
                BigDecimal.ONE, BigDecimal.ZERO, Moneda.COP))
                .isInstanceOf(EstadoInvalidoException.class);

        p.activar();
        p.actualizar("Nuevo", TipoProducto.CUENTA_AHORROS, null, BigDecimal.ONE, BigDecimal.ZERO, Moneda.COP);
        assertThat(p.getNombre()).isEqualTo("Nuevo");
    }

    @Test
    @DisplayName("Desactivar dos veces no vuelve a reportar cambio")
    void desactivarEsIdempotente() {
        Producto p = productoValido();
        assertThat(p.desactivar()).isTrue();
        assertThat(p.desactivar()).isFalse();
    }

    @Test
    @DisplayName("La actualización también valida la regla de USD")
    void actualizarValidaUsd() {
        Producto p = productoValido();
        assertThatThrownBy(() -> p.actualizar("X", TipoProducto.TARJETA_CREDITO, null,
                BigDecimal.ONE, BigDecimal.ZERO, Moneda.USD))
                .isInstanceOf(ReglaNegocioException.class);
    }
}
