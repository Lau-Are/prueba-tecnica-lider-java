package com.banco.solicitudes.infrastructure.client;

import com.banco.solicitudes.infrastructure.web.CorrelationIdFilter;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class RestClientConfig {

    /**
     * Cliente HTTP hacia productos con tiempos máximos de espera explícitos: sin timeout,
     * un servicio lento dejaría hilos colgados indefinidamente.
     * El interceptor propaga el X-Correlation-Id para seguir la petición entre servicios.
     */
    @Bean
    RestClient productosRestClient(RestClient.Builder builder,
                                   @Value("${app.productos.url}") String urlBase,
                                   @Value("${app.productos.connect-timeout:1s}") Duration connectTimeout,
                                   @Value("${app.productos.read-timeout:2s}") Duration readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        return builder
                .baseUrl(urlBase)
                .requestFactory(factory)
                .requestInterceptor((request, body, execution) -> {
                    String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
                    if (correlationId != null) {
                        request.getHeaders().set(CorrelationIdFilter.HEADER, correlationId);
                    }
                    return execution.execute(request, body);
                })
                .build();
    }
}
