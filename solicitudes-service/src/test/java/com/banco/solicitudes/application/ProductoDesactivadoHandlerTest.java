package com.banco.solicitudes.application;

import com.banco.solicitudes.application.port.EventoProcesadoRepository;
import com.banco.solicitudes.application.port.SolicitudRepository;
import com.banco.solicitudes.domain.model.EstadoSolicitud;
import com.banco.solicitudes.domain.model.EventoProcesado;
import com.banco.solicitudes.domain.model.ReglasApertura;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductoDesactivadoHandlerTest {

    @Mock
    private SolicitudRepository solicitudes;
    @Mock
    private EventoProcesadoRepository eventos;
    @InjectMocks
    private ProductoDesactivadoHandler handler;

    @Test
    void rechazaLasPendientesDelProducto() {
        UUID eventId = UUID.randomUUID();
        when(eventos.existsById(eventId)).thenReturn(false);
        when(solicitudes.rechazarPendientesDeProducto(eq("CDT-360"), eq(ReglasApertura.PRODUCTO_DESACTIVADO),
                any(Instant.class), eq(EstadoSolicitud.PENDIENTE), eq(EstadoSolicitud.RECHAZADA))).thenReturn(3);

        assertThat(handler.procesar(eventId, "CDT-360")).isEqualTo(3);
        verify(eventos).save(any(EventoProcesado.class));
    }

    @Test
    void ignoraElEventoSiLlegaDosVeces() {
        UUID eventId = UUID.randomUUID();
        when(eventos.existsById(eventId)).thenReturn(true);

        assertThat(handler.procesar(eventId, "CDT-360")).isZero();
        verify(eventos, never()).save(any());
        verify(solicitudes, never()).rechazarPendientesDeProducto(anyString(), anyString(), any(), any(), any());
    }
}
