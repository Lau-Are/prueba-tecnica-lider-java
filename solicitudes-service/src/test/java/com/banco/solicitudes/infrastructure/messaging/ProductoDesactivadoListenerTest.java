package com.banco.solicitudes.infrastructure.messaging;

import com.banco.solicitudes.application.ProductoDesactivadoHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ProductoDesactivadoListenerTest {

    private final ProductoDesactivadoHandler handler = mock(ProductoDesactivadoHandler.class);
    private final ProductoDesactivadoListener listener =
            new ProductoDesactivadoListener(handler, new ObjectMapper().registerModule(new JavaTimeModule()));

    @Test
    void delegaUnMensajeValido() {
        UUID eventId = UUID.randomUUID();
        String json = """
                {"eventId":"%s","codigoProducto":"CDT-360","fecha":"2026-12-18T15:00:00Z"}
                """.formatted(eventId);

        listener.escuchar(new ConsumerRecord<>("productos.producto-desactivado", 0, 0L, "CDT-360", json));

        verify(handler).procesar(eventId, "CDT-360");
    }

    @Test
    void unJsonRotoNoSeReintentaYVaALaDlt() {
        assertThatThrownBy(() -> listener.escuchar(
                new ConsumerRecord<>("productos.producto-desactivado", 0, 0L, "X", "{no-es-json")))
                .isInstanceOf(MensajeInvalidoException.class);
        verify(handler, never()).procesar(any(), anyString());
    }
}
