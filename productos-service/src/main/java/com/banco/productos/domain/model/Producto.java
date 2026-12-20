package com.banco.productos.domain.model;

import com.banco.productos.domain.exception.EstadoInvalidoException;
import com.banco.productos.domain.exception.ReglaNegocioException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;

/**
 * Agregado Producto. Las reglas de negocio viven aquí (modelo rico), no en el servicio,
 * para que no se puedan saltar desde ningún caso de uso.
 */
@Entity
@Table(name = "producto")
public class Producto {

    private static final BigDecimal TASA_MAXIMA = new BigDecimal("100");
    private static final Set<TipoProducto> TIPOS_PERMITIDOS_EN_USD =
            EnumSet.of(TipoProducto.CUENTA_AHORROS, TipoProducto.CDT);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false, length = 30)
    private String codigo;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoProducto tipo;

    @Column(length = 500)
    private String descripcion;

    @Column(name = "tasa_interes", nullable = false, precision = 5, scale = 2)
    private BigDecimal tasaInteres;

    @Column(name = "monto_minimo", nullable = false, precision = 19, scale = 2)
    private BigDecimal montoMinimo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private Moneda moneda;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EstadoProducto estado;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private Instant fechaCreacion;

    @Column(name = "fecha_actualizacion", nullable = false)
    private Instant fechaActualizacion;

    /** Bloqueo optimista: evita que dos actualizaciones simultáneas se pisen. */
    @Version
    private Long version;

    protected Producto() {
        // requerido por JPA
    }

    public static Producto crear(String codigo, String nombre, TipoProducto tipo, String descripcion,
                                 BigDecimal tasaInteres, BigDecimal montoMinimo, Moneda moneda) {
        Producto p = new Producto();
        p.codigo = codigo;
        p.asignarDatos(nombre, tipo, descripcion, tasaInteres, montoMinimo, moneda);
        p.estado = EstadoProducto.ACTIVO;
        return p;
    }

    public void actualizar(String nombre, TipoProducto tipo, String descripcion,
                           BigDecimal tasaInteres, BigDecimal montoMinimo, Moneda moneda) {
        if (!estaActivo()) {
            throw new EstadoInvalidoException(
                    "El producto " + codigo + " está inactivo; debe reactivarse antes de actualizarlo");
        }
        asignarDatos(nombre, tipo, descripcion, tasaInteres, montoMinimo, moneda);
    }

    /** @return true si el estado cambió (permite no publicar eventos repetidos). */
    public boolean desactivar() {
        if (estado == EstadoProducto.INACTIVO) {
            return false;
        }
        estado = EstadoProducto.INACTIVO;
        return true;
    }

    public void activar() {
        estado = EstadoProducto.ACTIVO;
    }

    public boolean estaActivo() {
        return estado == EstadoProducto.ACTIVO;
    }

    private void asignarDatos(String nombre, TipoProducto tipo, String descripcion,
                              BigDecimal tasaInteres, BigDecimal montoMinimo, Moneda moneda) {
        validarTasa(tasaInteres);
        validarMontoMinimo(montoMinimo);
        validarMonedaSegunTipo(tipo, moneda);
        this.nombre = nombre;
        this.tipo = tipo;
        this.descripcion = descripcion;
        this.tasaInteres = tasaInteres;
        this.montoMinimo = montoMinimo;
        this.moneda = moneda;
    }

    private static void validarTasa(BigDecimal tasa) {
        if (tasa == null || tasa.signum() < 0 || tasa.compareTo(TASA_MAXIMA) > 0) {
            throw new ReglaNegocioException("La tasa de interés debe estar entre 0 y 100");
        }
    }

    private static void validarMontoMinimo(BigDecimal monto) {
        if (monto == null || monto.signum() < 0) {
            throw new ReglaNegocioException("El monto mínimo de apertura no puede ser negativo");
        }
    }

    private static void validarMonedaSegunTipo(TipoProducto tipo, Moneda moneda) {
        if (moneda == Moneda.USD && !TIPOS_PERMITIDOS_EN_USD.contains(tipo)) {
            throw new ReglaNegocioException(
                    "Los productos en USD solo pueden ser cuentas de ahorros o CDT");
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

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
    public TipoProducto getTipo() { return tipo; }
    public String getDescripcion() { return descripcion; }
    public BigDecimal getTasaInteres() { return tasaInteres; }
    public BigDecimal getMontoMinimo() { return montoMinimo; }
    public Moneda getMoneda() { return moneda; }
    public EstadoProducto getEstado() { return estado; }
    public Instant getFechaCreacion() { return fechaCreacion; }
    public Instant getFechaActualizacion() { return fechaActualizacion; }
    public Long getVersion() { return version; }
}
