package com.banco.solicitudes.infrastructure.messaging;

import com.banco.solicitudes.application.ProductoDesactivadoHandler;
import com.banco.solicitudes.infrastructure.web.CorrelationIdFilter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Adaptador de entrada desde Kafka: traduce el mensaje y delega en el caso de uso. */
@Component
public class ProductoDesactivadoListener {

    private final ProductoDesactivadoHandler handler;
    private final ObjectMapper objectMapper;

    public ProductoDesactivadoListener(ProductoDesactivadoHandler handler, ObjectMapper objectMapper) {
        this.handler = handler;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${app.kafka.topico-producto-desactivado}", groupId = "${spring.kafka.consumer.group-id}")
    public void escuchar(ConsumerRecord<String, String> registro) {
        Header header = registro.headers().lastHeader(CorrelationIdFilter.HEADER);
        String correlationId = header != null
                ? new String(header.value(), StandardCharsets.UTF_8)
                : UUID.randomUUID().toString();
        MDC.put(CorrelationIdFilter.MDC_KEY, correlationId);
        try {
            ProductoDesactivadoMensaje mensaje = leer(registro.value());
            handler.procesar(mensaje.eventId(), mensaje.codigoProducto());
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }
    }

    private ProductoDesactivadoMensaje leer(String json) {
        try {
            ProductoDesactivadoMensaje m = objectMapper.readValue(json, ProductoDesactivadoMensaje.class);
            if (m.eventId() == null || m.codigoProducto() == null || m.codigoProducto().isBlank()) {
                throw new MensajeInvalidoException("Mensaje sin eventId o codigoProducto: " + json, null);
            }
            return m;
        } catch (JsonProcessingException e) {
            throw new MensajeInvalidoException("JSON inválido: " + json, e);
        }
    }
}
