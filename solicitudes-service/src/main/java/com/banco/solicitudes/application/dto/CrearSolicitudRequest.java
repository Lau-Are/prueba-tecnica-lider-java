package com.banco.solicitudes.application.dto;

import com.banco.solicitudes.domain.model.Moneda;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record CrearSolicitudRequest(
        @NotBlank @Pattern(regexp = "^[0-9]{5,15}$", message = "debe tener entre 5 y 15 dígitos")
        String documentoCliente,
        @NotBlank @Pattern(regexp = "^[A-Z0-9_-]{1,30}$", message = "código de producto inválido")
        String codigoProducto,
        @NotNull @PositiveOrZero @Digits(integer = 17, fraction = 2)
        BigDecimal montoInicial,
        @NotNull Moneda moneda
) {
}
