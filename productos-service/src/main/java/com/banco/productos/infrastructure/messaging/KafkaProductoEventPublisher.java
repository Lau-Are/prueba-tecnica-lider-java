package com.banco.productos.infrastructure.messaging;

import com.banco.productos.application.port.ProductoEventPublisher;
import com.banco.productos.domain.event.ProductoDesactivadoEvent;
import com.banco.productos.infrastructure.web.CorrelationIdFilter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;

/**
 * Adaptador de salida hacia Kafka. Envía el evento solo cuando la transacción de BD hizo commit.
 * Clave del mensaje = código del producto, para conservar el orden por producto.
 */
@Component
public class KafkaProductoEventPublisher implements ProductoEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaProductoEventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String topico;

    public KafkaProductoEventPublisher(KafkaTemplate<String, String> kafkaTemplate,
                                       ObjectMapper objectMapper,
                                       @Value("${app.kafka.topico-producto-desactivado}") String topico) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.topico = topico;
    }

    @Override
    public void publicar(ProductoDesactivadoEvent evento) {
        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    enviar(evento, correlationId);
                }
            });
        } else {
            enviar(evento, correlationId);
        }
    }

    private void enviar(ProductoDesactivadoEvent evento, String correlationId) {
        try {
            String json = objectMapper.writeValueAsString(evento);
            ProducerRecord<String, String> registro = new ProducerRecord<>(topico, evento.codigoProducto(), json);
            if (correlationId != null) {
                registro.headers().add(CorrelationIdFilter.HEADER, correlationId.getBytes(StandardCharsets.UTF_8));
            }
            kafkaTemplate.send(registro).whenComplete((resultado, error) -> {
                if (error != null) {
                    log.error("No se pudo publicar evento {} del producto {}",
                            evento.eventId(), evento.codigoProducto(), error);
                } else {
                    log.info("Evento publicado eventId={} producto={} offset={}", evento.eventId(),
                            evento.codigoProducto(), resultado.getRecordMetadata().offset());
                }
            });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo serializar el evento", e);
        }
    }
}
