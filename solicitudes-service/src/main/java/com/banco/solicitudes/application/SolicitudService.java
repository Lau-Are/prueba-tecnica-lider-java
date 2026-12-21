package com.banco.solicitudes.application;

import com.banco.solicitudes.application.dto.CrearSolicitudRequest;
import com.banco.solicitudes.application.dto.PaginaResponse;
import com.banco.solicitudes.application.dto.SolicitudResponse;
import com.banco.solicitudes.application.port.ProductoClient;
import com.banco.solicitudes.application.port.SolicitudRepository;
import com.banco.solicitudes.domain.exception.EstadoInvalidoException;
import com.banco.solicitudes.domain.exception.SolicitudDuplicadaException;
import com.banco.solicitudes.domain.exception.SolicitudNoEncontradaException;
import com.banco.solicitudes.domain.model.EstadoSolicitud;
import com.banco.solicitudes.domain.model.ProductoInfo;
import com.banco.solicitudes.domain.model.ReglasApertura;
import com.banco.solicitudes.domain.model.Solicitud;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
public class SolicitudService {

    private static final Logger log = LoggerFactory.getLogger(SolicitudService.class);

    private final SolicitudRepository repositorio;
    private final ProductoClient productoClient;

    public SolicitudService(SolicitudRepository repositorio, ProductoClient productoClient) {
        this.repositorio = repositorio;
        this.productoClient = productoClient;
    }

    public SolicitudResponse crear(CrearSolicitudRequest req) {
        if (repositorio.existsByDocumentoClienteAndCodigoProductoAndEstado(
                req.documentoCliente(), req.codigoProducto(), EstadoSolicitud.PENDIENTE)) {
            throw new SolicitudDuplicadaException(req.documentoCliente(), req.codigoProducto());
        }

        // sin @Transactional a proposito: no quiero tener la conexion a BD abierta mientras llamo a productos
        Optional<ProductoInfo> producto = productoClient.consultar(req.codigoProducto());

        Solicitud solicitud = Solicitud.nueva(req.documentoCliente(), req.codigoProducto(),
                req.montoInicial(), req.moneda());
        ReglasApertura.motivoRechazo(producto, req.montoInicial(), req.moneda())
                .ifPresent(solicitud::rechazar);

        try {
            solicitud = repositorio.saveAndFlush(solicitud);
        } catch (DataIntegrityViolationException e) {
            // dos requests iguales al mismo tiempo: las frena el indice unico parcial
            throw new SolicitudDuplicadaException(req.documentoCliente(), req.codigoProducto());
        }
        log.info("Solicitud creada id={} producto={} estado={}",
                solicitud.getId(), solicitud.getCodigoProducto(), solicitud.getEstado());
        return SolicitudResponse.de(solicitud);
    }

    public SolicitudResponse aprobar(UUID id) {
        Solicitud solicitud = buscar(id);
        if (!solicitud.estaPendiente()) {
            throw new EstadoInvalidoException(
                    "Solo se pueden aprobar solicitudes pendientes; esta está " + solicitud.getEstado());
        }

        Optional<ProductoInfo> producto = productoClient.consultar(solicitud.getCodigoProducto());
        if (producto.isEmpty()) {
            solicitud.rechazar(ReglasApertura.PRODUCTO_NO_EXISTE);
        } else if (!producto.get().activo()) {
            solicitud.rechazar(ReglasApertura.PRODUCTO_DESACTIVADO);
        } else {
            solicitud.aprobar();
        }

        // si el evento de desactivacion la rechazo en paralelo, @Version hace fallar esto (409)
        solicitud = repositorio.saveAndFlush(solicitud);
        log.info("Solicitud {} resultado={}", id, solicitud.getEstado());
        return SolicitudResponse.de(solicitud);
    }

    @Transactional(readOnly = true)
    public SolicitudResponse obtener(UUID id) {
        return SolicitudResponse.de(buscar(id));
    }

    @Transactional(readOnly = true)
    public PaginaResponse<SolicitudResponse> listarPorCliente(String documentoCliente, Pageable pageable) {
        return PaginaResponse.de(repositorio.findByDocumentoCliente(documentoCliente, pageable)
                .map(SolicitudResponse::de));
    }

    private Solicitud buscar(UUID id) {
        return repositorio.findById(id).orElseThrow(() -> new SolicitudNoEncontradaException(id));
    }
}
