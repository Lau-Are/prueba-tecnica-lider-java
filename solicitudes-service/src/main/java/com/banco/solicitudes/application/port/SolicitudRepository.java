package com.banco.solicitudes.application.port;

import com.banco.solicitudes.domain.model.EstadoSolicitud;
import com.banco.solicitudes.domain.model.Solicitud;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface SolicitudRepository extends JpaRepository<Solicitud, UUID> {

    boolean existsByDocumentoClienteAndCodigoProductoAndEstado(String documentoCliente, String codigoProducto,
                                                               EstadoSolicitud estado);

    Page<Solicitud> findByDocumentoCliente(String documentoCliente, Pageable pageable);

    /**
     * Rechaza en una sola sentencia todas las pendientes de un producto.
     * Sube la versión para que una aprobación concurrente falle por bloqueo optimista.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Solicitud s
               set s.estado = :rechazada, s.motivoRechazo = :motivo,
                   s.fechaActualizacion = :ahora, s.version = s.version + 1
             where s.codigoProducto = :codigo and s.estado = :pendiente
            """)
    int rechazarPendientesDeProducto(@Param("codigo") String codigoProducto,
                                     @Param("motivo") String motivo,
                                     @Param("ahora") Instant ahora,
                                     @Param("pendiente") EstadoSolicitud pendiente,
                                     @Param("rechazada") EstadoSolicitud rechazada);
}
