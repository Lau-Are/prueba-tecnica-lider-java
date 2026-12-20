package com.banco.productos.application.dto;

import com.banco.productos.domain.model.EstadoProducto;
import com.banco.productos.domain.model.Moneda;
import com.banco.productos.domain.model.Producto;
import com.banco.productos.domain.model.TipoProducto;

import java.math.BigDecimal;
import java.time.Instant;

/** DTO inmutable: es lo que se guarda en caché, nunca la entidad JPA. */
public record ProductoResponse(
        String codigo,
        String nombre,
        TipoProducto tipo,
        String descripcion,
        BigDecimal tasaInteres,
        BigDecimal montoMinimo,
        Moneda moneda,
        EstadoProducto estado,
        Instant fechaCreacion,
        Instant fechaActualizacion
) {
    public static ProductoResponse de(Producto p) {
        return new ProductoResponse(p.getCodigo(), p.getNombre(), p.getTipo(), p.getDescripcion(),
                p.getTasaInteres(), p.getMontoMinimo(), p.getMoneda(), p.getEstado(),
                p.getFechaCreacion(), p.getFechaActualizacion());
    }
}
