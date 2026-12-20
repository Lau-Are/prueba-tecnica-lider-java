package com.banco.productos.application.dto;

import com.banco.productos.domain.model.Moneda;
import com.banco.productos.domain.model.TipoProducto;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** No incluye el código: es la identidad del producto y no se puede modificar. */
public record ActualizarProductoRequest(
        @NotBlank @Size(max = 120) String nombre,
        @NotNull TipoProducto tipo,
        @Size(max = 500) String descripcion,
        @NotNull @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2)
        BigDecimal tasaInteres,
        @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2)
        BigDecimal montoMinimo,
        @NotNull Moneda moneda
) {
}
