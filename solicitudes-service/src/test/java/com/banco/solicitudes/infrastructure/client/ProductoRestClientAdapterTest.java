package com.banco.solicitudes.infrastructure.client;

import com.banco.solicitudes.domain.exception.ServicioProductosNoDisponibleException;
import com.banco.solicitudes.domain.model.Moneda;
import com.banco.solicitudes.domain.model.ProductoInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Simula las respuestas HTTP reales del microservicio de productos (JSON, 404, 500). */
class ProductoRestClientAdapterTest {

    private MockRestServiceServer servidorProductos;
    private ProductoRestClientAdapter adaptador;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://productos");
        servidorProductos = MockRestServiceServer.bindTo(builder).build();
        adaptador = new ProductoRestClientAdapter(builder.build());
    }

    @Test
    void mapeaLaRespuestaDeProductos() {
        servidorProductos.expect(requestTo("http://productos/api/v1/productos/CDT-360"))
                .andRespond(withSuccess("""
                        {"codigo":"CDT-360","nombre":"CDT 360 días","tipo":"CDT","tasaInteres":11.2,
                         "montoMinimo":1000000,"moneda":"COP","estado":"ACTIVO"}
                        """, MediaType.APPLICATION_JSON));

        Optional<ProductoInfo> producto = adaptador.consultar("CDT-360");

        assertThat(producto).isPresent();
        assertThat(producto.get().activo()).isTrue();
        assertThat(producto.get().moneda()).isEqualTo(Moneda.COP);
        assertThat(producto.get().montoMinimo()).isEqualByComparingTo("1000000");
        servidorProductos.verify();
    }

    @Test
    void un404SignificaQueNoExiste() {
        servidorProductos.expect(requestTo("http://productos/api/v1/productos/NO"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThat(adaptador.consultar("NO")).isEmpty();
    }

    @Test
    void un500SePropagaParaQueResilience4jReintente() {
        servidorProductos.expect(requestTo("http://productos/api/v1/productos/CDT-360"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> adaptador.consultar("CDT-360")).isInstanceOf(HttpServerErrorException.class);
    }

    @Test
    void elFallbackConvierteLaFallaEnServicioNoDisponible() {
        assertThatThrownBy(() -> adaptador.productosNoDisponible("CDT-360",
                new ResourceAccessException("timeout")))
                .isInstanceOf(ServicioProductosNoDisponibleException.class)
                .hasMessageContaining("Intenta de nuevo");
    }
}
