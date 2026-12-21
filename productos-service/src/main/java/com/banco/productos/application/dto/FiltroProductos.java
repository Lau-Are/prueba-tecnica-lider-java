package com.banco.productos.application.dto;

import com.banco.productos.domain.model.EstadoProducto;
import com.banco.productos.domain.model.TipoProducto;

import java.math.BigDecimal;

public record FiltroProductos(TipoProducto tipo, EstadoProducto estado, BigDecimal tasaMin, BigDecimal tasaMax) {
}
