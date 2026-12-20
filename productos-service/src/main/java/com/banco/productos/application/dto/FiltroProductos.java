package com.banco.productos.application.dto;

import com.banco.productos.domain.model.EstadoProducto;
import com.banco.productos.domain.model.TipoProducto;

import java.math.BigDecimal;

/** Todos los filtros son opcionales; null significa "no filtrar por este campo". */
public record FiltroProductos(TipoProducto tipo, EstadoProducto estado, BigDecimal tasaMin, BigDecimal tasaMax) {
}
