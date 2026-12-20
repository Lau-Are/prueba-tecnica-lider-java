package com.banco.productos.application;

import com.banco.productos.application.dto.ActualizarProductoRequest;
import com.banco.productos.application.port.ProductoEventPublisher;
import com.banco.productos.application.port.ProductoRepository;
import com.banco.productos.domain.model.Moneda;
import com.banco.productos.domain.model.Producto;
import com.banco.productos.domain.model.TipoProducto;
import com.banco.productos.infrastructure.config.CacheConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Contexto mínimo de Spring (sin BD ni Kafka) para comprobar que la caché funciona y se actualiza. */
@SpringJUnitConfig(classes = {CacheConfig.class, ProductoService.class})
class ProductoCacheTest {

    @Autowired
    private ProductoService servicio;
    @MockitoBean
    private ProductoRepository repositorio;
    @MockitoBean
    private ProductoEventPublisher publicador;

    @Test
    void laSegundaConsultaSaleDeCacheYSeRefrescaAlActualizar() {
        Producto p = Producto.crear("CDT-1", "CDT", TipoProducto.CDT, null,
                new BigDecimal("10.00"), BigDecimal.TEN, Moneda.COP);
        when(repositorio.findByCodigo("CDT-1")).thenReturn(Optional.of(p));
        when(repositorio.saveAndFlush(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

        servicio.obtenerPorCodigo("CDT-1");
        servicio.obtenerPorCodigo("CDT-1");
        verify(repositorio, times(1)).findByCodigo("CDT-1");

        servicio.actualizar("CDT-1", new ActualizarProductoRequest("CDT nuevo", TipoProducto.CDT, null,
                new BigDecimal("12.00"), BigDecimal.TEN, Moneda.COP));

        assertThat(servicio.obtenerPorCodigo("CDT-1").tasaInteres()).isEqualByComparingTo("12.00");
        // findByCodigo: 1 de la primera consulta + 1 de actualizar; la última consulta salió de caché
        verify(repositorio, times(2)).findByCodigo("CDT-1");
    }
}
