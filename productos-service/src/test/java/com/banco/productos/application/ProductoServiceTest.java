package com.banco.productos.application;

import com.banco.productos.application.dto.CrearProductoRequest;
import com.banco.productos.application.dto.FiltroProductos;
import com.banco.productos.application.dto.ProductoResponse;
import com.banco.productos.application.port.ProductoEventPublisher;
import com.banco.productos.application.port.ProductoRepository;
import com.banco.productos.domain.event.ProductoDesactivadoEvent;
import com.banco.productos.domain.exception.ProductoDuplicadoException;
import com.banco.productos.domain.exception.ProductoNoEncontradoException;
import com.banco.productos.domain.exception.ReglaNegocioException;
import com.banco.productos.domain.model.EstadoProducto;
import com.banco.productos.domain.model.Moneda;
import com.banco.productos.domain.model.Producto;
import com.banco.productos.domain.model.TipoProducto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock
    private ProductoRepository repositorio;
    @Mock
    private ProductoEventPublisher publicador;
    @InjectMocks
    private ProductoService servicio;

    private Producto ahorros() {
        return Producto.crear("AHO-1", "Ahorros", TipoProducto.CUENTA_AHORROS, null,
                BigDecimal.ONE, BigDecimal.TEN, Moneda.COP);
    }

    @Test
    void creaProducto() {
        var req = new CrearProductoRequest("AHO-1", "Ahorros", TipoProducto.CUENTA_AHORROS, null,
                BigDecimal.ONE, BigDecimal.TEN, Moneda.COP);
        when(repositorio.existsByCodigo("AHO-1")).thenReturn(false);
        when(repositorio.saveAndFlush(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductoResponse resp = servicio.crear(req);

        assertThat(resp.codigo()).isEqualTo("AHO-1");
        assertThat(resp.estado()).isEqualTo(EstadoProducto.ACTIVO);
    }

    @Test
    void noPermiteCodigoDuplicado() {
        var req = new CrearProductoRequest("AHO-1", "Ahorros", TipoProducto.CUENTA_AHORROS, null,
                BigDecimal.ONE, BigDecimal.TEN, Moneda.COP);
        when(repositorio.existsByCodigo("AHO-1")).thenReturn(true);

        assertThatThrownBy(() -> servicio.crear(req)).isInstanceOf(ProductoDuplicadoException.class);
        verify(repositorio, never()).saveAndFlush(any());
    }

    @Test
    void lanzaNoEncontrado() {
        when(repositorio.findByCodigo("NO")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.obtenerPorCodigo("NO")).isInstanceOf(ProductoNoEncontradoException.class);
    }

    @Test
    void desactivarPublicaEvento() {
        Producto p = ahorros();
        when(repositorio.findByCodigo("AHO-1")).thenReturn(Optional.of(p));
        when(repositorio.saveAndFlush(p)).thenReturn(p);

        ProductoResponse resp = servicio.desactivar("AHO-1");

        assertThat(resp.estado()).isEqualTo(EstadoProducto.INACTIVO);
        ArgumentCaptor<ProductoDesactivadoEvent> captor = ArgumentCaptor.forClass(ProductoDesactivadoEvent.class);
        verify(publicador).publicar(captor.capture());
        assertThat(captor.getValue().codigoProducto()).isEqualTo("AHO-1");
        assertThat(captor.getValue().eventId()).isNotNull();
    }

    @Test
    void desactivarUnInactivoNoPublicaDeNuevo() {
        Producto p = ahorros();
        p.desactivar();
        when(repositorio.findByCodigo("AHO-1")).thenReturn(Optional.of(p));
        when(repositorio.saveAndFlush(p)).thenReturn(p);

        servicio.desactivar("AHO-1");

        verify(publicador, never()).publicar(any());
    }

    @Test
    void validaRangoDeTasaEnFiltro() {
        var filtro = new FiltroProductos(null, null, new BigDecimal("10"), new BigDecimal("5"));
        assertThatThrownBy(() -> servicio.listar(filtro, Pageable.unpaged()))
                .isInstanceOf(ReglaNegocioException.class);
    }
}
