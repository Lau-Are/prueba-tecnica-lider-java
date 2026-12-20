package com.banco.solicitudes.application;

import com.banco.solicitudes.application.port.EventoProcesadoRepository;
import com.banco.solicitudes.application.port.SolicitudRepository;
import com.banco.solicitudes.domain.model.EstadoSolicitud;
import com.banco.solicitudes.domain.model.EventoProcesado;
import com.banco.solicitudes.domain.model.ReglasApertura;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Caso de uso disparado por el evento "producto desactivado".
 * Idempotente: registrar el eventId y rechazar las pendientes ocurre en la MISMA transacción,
 * así que o se hacen las dos cosas o ninguna. Si el evento llega dos veces, la segunda se ignora.
 */
@Service
public class ProductoDesactivadoHandler {

    static final String TIPO_EVENTO = "ProductoDesactivado";
    private static final Logger log = LoggerFactory.getLogger(ProductoDesactivadoHandler.class);

    private final SolicitudRepository solicitudes;
    private final EventoProcesadoRepository eventosProcesados;

    public ProductoDesactivadoHandler(SolicitudRepository solicitudes, EventoProcesadoRepository eventosProcesados) {
        this.solicitudes = solicitudes;
        this.eventosProcesados = eventosProcesados;
    }

    /** @return cuántas solicitudes se rechazaron (0 si el evento ya se había procesado). */
    @Transactional
    public int procesar(UUID eventId, String codigoProducto) {
        if (eventosProcesados.existsById(eventId)) {
            log.info("Evento {} ya procesado; se ignora (entrega duplicada)", eventId);
            return 0;
        }
        eventosProcesados.save(new EventoProcesado(eventId, TIPO_EVENTO));
        int rechazadas = solicitudes.rechazarPendientesDeProducto(codigoProducto,
                ReglasApertura.PRODUCTO_DESACTIVADO, Instant.now(),
                EstadoSolicitud.PENDIENTE, EstadoSolicitud.RECHAZADA);
        log.info("Producto {} desactivado: {} solicitudes pendientes rechazadas", codigoProducto, rechazadas);
        return rechazadas;
    }
}
