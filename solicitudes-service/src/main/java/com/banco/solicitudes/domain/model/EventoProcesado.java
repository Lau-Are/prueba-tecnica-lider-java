package com.banco.solicitudes.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

/**
 * Registro de eventos ya procesados: hace idempotente al consumidor.
 * Implementa Persistable para que save() haga INSERT directo (y falle por PK si se duplica).
 */
@Entity
@Table(name = "evento_procesado")
public class EventoProcesado implements Persistable<UUID> {

    @Id
    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "tipo", nullable = false, length = 60)
    private String tipo;

    @Column(name = "fecha_procesado", nullable = false)
    private Instant fechaProcesado;

    @Transient
    private boolean nuevo = true;

    protected EventoProcesado() {
        this.nuevo = false;
    }

    public EventoProcesado(UUID eventId, String tipo) {
        this.eventId = eventId;
        this.tipo = tipo;
        this.fechaProcesado = Instant.now();
    }

    @Override
    public UUID getId() {
        return eventId;
    }

    @Override
    public boolean isNew() {
        return nuevo;
    }
}
