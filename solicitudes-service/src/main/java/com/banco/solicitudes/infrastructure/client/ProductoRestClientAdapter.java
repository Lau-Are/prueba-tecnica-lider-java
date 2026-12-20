package com.banco.solicitudes.infrastructure.client;

import com.banco.solicitudes.application.port.ProductoClient;
import com.banco.solicitudes.domain.exception.ServicioProductosNoDisponibleException;
import com.banco.solicitudes.domain.model.ProductoInfo;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * Adaptador REST hacia productos con Resilience4j:
 *  - Retry (externo): reintenta timeouts y 5xx con espera exponencial.
 *  - CircuitBreaker (interno): si productos falla mucho, deja de llamarlo un tiempo y responde de inmediato.
 * Un 404 NO es una falla técnica: significa "el producto no existe" y no se reintenta.
 */
@Component
public class ProductoRestClientAdapter implements ProductoClient {

    static final String RESILIENCIA = "productos";
    private static final Logger log = LoggerFactory.getLogger(ProductoRestClientAdapter.class);

    private final RestClient restClient;

    public ProductoRestClientAdapter(RestClient productosRestClient) {
        this.restClient = productosRestClient;
    }

    @Override
    @Retry(name = RESILIENCIA, fallbackMethod = "productosNoDisponible")
    @CircuitBreaker(name = RESILIENCIA)
    public Optional<ProductoInfo> consultar(String codigoProducto) {
        try {
            ProductoInfo producto = restClient.get()
                    .uri("/api/v1/productos/{codigo}", codigoProducto)
                    .retrieve()
                    .body(ProductoInfo.class);
            return Optional.ofNullable(producto);
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    /** Se ejecuta cuando se agotan los reintentos o el circuito está abierto. */
    public Optional<ProductoInfo> productosNoDisponible(String codigoProducto, Throwable causa) {
        if (causa instanceof HttpClientErrorException errorCliente) {
            // Un 4xx distinto de 404 es un error de programación nuestro, no una caída: no se disfraza de 503.
            throw errorCliente;
        }
        log.warn("Productos no disponible al consultar {}: {}", codigoProducto, causa.toString());
        throw new ServicioProductosNoDisponibleException(
                "El servicio de productos no está disponible en este momento. Intenta de nuevo en unos minutos.",
                causa);
    }
}
