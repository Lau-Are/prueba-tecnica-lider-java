package com.banco.solicitudes.domain.model;

import com.banco.solicitudes.domain.exception.EstadoInvalidoException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "solicitud")
public class Solicitud {

    /** UUID y no un número consecutivo: no se puede adivinar el id de la solicitud de otro cliente. */
    @Id
    private UUID id;

    @Column(name = "documento_cliente", nullable = false, length = 20)
    private String documentoCliente;

    @Column(name = "codigo_producto", nullable = false, length = 30)
    private String codigoProducto;

    @Column(name = "monto_inicial", nullable = false, precision = 19, scale = 2)
    private BigDecimal montoInicial;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private Moneda moneda;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EstadoSolicitud estado;

    @Column(name = "motivo_rechazo", length = 255)
    private String motivoRechazo;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private Instant fechaCreacion;

    @Column(name = "fecha_actualizacion", nullable = false)
    private Instant fechaActualizacion;

    @Version
    private Long version;

    protected Solicitud() {
    }

    public static Solicitud nueva(String documentoCliente, String codigoProducto, BigDecimal montoInicial, Moneda moneda) {
        Solicitud s = new Solicitud();
        s.id = UUID.randomUUID();
        s.documentoCliente = documentoCliente;
        s.codigoProducto = codigoProducto;
        s.montoInicial = montoInicial;
        s.moneda = moneda;
        s.estado = EstadoSolicitud.PENDIENTE;
        return s;
    }

    public void aprobar() {
        exigirPendiente("aprobar");
        estado = EstadoSolicitud.APROBADA;
    }

    public void rechazar(String motivo) {
        exigirPendiente("rechazar");
        estado = EstadoSolicitud.RECHAZADA;
        motivoRechazo = motivo;
    }

    public boolean estaPendiente() {
        return estado == EstadoSolicitud.PENDIENTE;
    }

    private void exigirPendiente(String accion) {
        if (!estaPendiente()) {
            throw new EstadoInvalidoException(
                    "No se puede " + accion + " la solicitud " + id + " porque está " + estado);
        }
    }

    @PrePersist
    void alCrear() {
        Instant ahora = Instant.now();
        fechaCreacion = ahora;
        fechaActualizacion = ahora;
    }

    @PreUpdate
    void alActualizar() {
        fechaActualizacion = Instant.now();
    }

    public UUID getId() { return id; }
    public String getDocumentoCliente() { return documentoCliente; }
    public String getCodigoProducto() { return codigoProducto; }
    public BigDecimal getMontoInicial() { return montoInicial; }
    public Moneda getMoneda() { return moneda; }
    public EstadoSolicitud getEstado() { return estado; }
    public String getMotivoRechazo() { return motivoRechazo; }
    public Instant getFechaCreacion() { return fechaCreacion; }
    public Instant getFechaActualizacion() { return fechaActualizacion; }
    public Long getVersion() { return version; }
}
