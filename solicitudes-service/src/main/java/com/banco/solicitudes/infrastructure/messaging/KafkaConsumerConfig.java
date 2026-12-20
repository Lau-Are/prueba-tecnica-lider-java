package com.banco.solicitudes.infrastructure.messaging;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

@Configuration
public class KafkaConsumerConfig {

    /**
     * Si procesar un evento falla (p. ej. la BD está caída), se reintenta con espera exponencial.
     * Si sigue fallando, el mensaje se envía a la Dead Letter Topic (&lt;tópico&gt;-dlt) para revisión,
     * en lugar de bloquear la partición o perderse en silencio.
     * Spring Boot conecta este bean automáticamente a los @KafkaListener.
     */
    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (registro, error) -> new org.apache.kafka.common.TopicPartition(
                        registro.topic() + "-dlt", registro.partition()));
        ExponentialBackOff backOff = new ExponentialBackOff(1_000L, 2.0);
        backOff.setMaxElapsedTime(15_000L);
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(MensajeInvalidoException.class);
        return handler;
    }
}
