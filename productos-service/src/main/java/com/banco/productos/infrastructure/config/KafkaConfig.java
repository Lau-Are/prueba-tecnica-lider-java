package com.banco.productos.infrastructure.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    /** El dueño del evento crea su tópico al arrancar (si ya existe, no hace nada). */
    @Bean
    NewTopic topicoProductoDesactivado(@Value("${app.kafka.topico-producto-desactivado}") String nombre) {
        return TopicBuilder.name(nombre).partitions(3).replicas(1).build();
    }
}
