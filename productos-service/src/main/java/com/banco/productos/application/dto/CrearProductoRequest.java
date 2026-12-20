package com.banco.productos.application.dto;

import com.banco.productos.domain.model.Moneda;
import com.banco.productos.domain.model.TipoProducto;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CrearProductoRequest(
        @NotBlank @Size(max = 30)
        @Pattern(regexp = "^[A-Z0-9_-]+$", message = "solo mayúsculas, números, guion y guion bajo")
        String codigo,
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
