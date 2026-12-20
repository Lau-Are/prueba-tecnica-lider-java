package com.banco.productos.application;

import com.banco.productos.application.dto.ActualizarProductoRequest;
import com.banco.productos.application.dto.CrearProductoRequest;
import com.banco.productos.application.dto.FiltroProductos;
import com.banco.productos.application.dto.PaginaResponse;
import com.banco.productos.application.dto.ProductoResponse;
import com.banco.productos.application.port.ProductoEventPublisher;
import com.banco.productos.application.port.ProductoRepository;
import com.banco.productos.domain.event.ProductoDesactivadoEvent;
import com.banco.productos.domain.exception.ProductoDuplicadoException;
import com.banco.productos.domain.exception.ProductoNoEncontradoException;
import com.banco.productos.domain.exception.ReglaNegocioException;
import com.banco.productos.domain.model.Producto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Casos de uso del catálogo. Orquesta; las reglas están en el agregado Producto. */
@Service
public class ProductoService {

    public static final String CACHE_PRODUCTOS = "productos";
    private static final Logger log = LoggerFactory.getLogger(ProductoService.class);

    private final ProductoRepository repositorio;
    private final ProductoEventPublisher publicadorEventos;

    public ProductoService(ProductoRepository repositorio, ProductoEventPublisher publicadorEventos) {
        this.repositorio = repositorio;
        this.publicadorEventos = publicadorEventos;
    }

    @Transactional
    @CachePut(cacheNames = CACHE_PRODUCTOS, key = "#result.codigo()")
    public ProductoResponse crear(CrearProductoRequest req) {
        if (repositorio.existsByCodigo(req.codigo())) {
            throw new ProductoDuplicadoException(req.codigo());
        }
        Producto producto = Producto.crear(req.codigo(), req.nombre(), req.tipo(), req.descripcion(),
                req.tasaInteres(), req.montoMinimo(), req.moneda());
        try {
            producto = repositorio.saveAndFlush(producto);
        } catch (DataIntegrityViolationException e) {
            // Dos peticiones simultáneas con el mismo código: la restricción UNIQUE de la BD es la última defensa.
            throw new ProductoDuplicadoException(req.codigo());
        }
        log.info("Producto creado codigo={}", producto.getCodigo());
        return ProductoResponse.de(producto);
    }

    /** Consulta muy frecuente: se sirve desde caché Caffeine. */
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CACHE_PRODUCTOS, key = "#codigo")
    public ProductoResponse obtenerPorCodigo(String codigo) {
        return ProductoResponse.de(buscar(codigo));
    }

    @Transactional(readOnly = true)
    public PaginaResponse<ProductoResponse> listar(FiltroProductos filtro, Pageable pageable) {
        if (filtro.tasaMin() != null && filtro.tasaMax() != null
                && filtro.tasaMin().compareTo(filtro.tasaMax()) > 0) {
            throw new ReglaNegocioException("tasaMin no puede ser mayor que tasaMax");
        }
        return PaginaResponse.de(repositorio.findAll(ProductoEspecificaciones.desde(filtro), pageable)
                .map(ProductoResponse::de));
    }

    @Transactional
    @CachePut(cacheNames = CACHE_PRODUCTOS, key = "#codigo")
    public ProductoResponse actualizar(String codigo, ActualizarProductoRequest req) {
        Producto producto = buscar(codigo);
        producto.actualizar(req.nombre(), req.tipo(), req.descripcion(),
                req.tasaInteres(), req.montoMinimo(), req.moneda());
        return ProductoResponse.de(repositorio.saveAndFlush(producto));
    }

    @Transactional
    @CachePut(cacheNames = CACHE_PRODUCTOS, key = "#codigo")
    public ProductoResponse desactivar(String codigo) {
        Producto producto = buscar(codigo);
        boolean cambio = producto.desactivar();
        producto = repositorio.saveAndFlush(producto);
        if (cambio) {
            // El adaptador publica después del commit: nunca se avisa de algo que no quedó guardado.
            publicadorEventos.publicar(ProductoDesactivadoEvent.de(codigo));
            log.info("Producto desactivado codigo={}", codigo);
        }
        return ProductoResponse.de(producto);
    }

    @Transactional
    @CachePut(cacheNames = CACHE_PRODUCTOS, key = "#codigo")
    public ProductoResponse activar(String codigo) {
        Producto producto = buscar(codigo);
        producto.activar();
        return ProductoResponse.de(repositorio.saveAndFlush(producto));
    }

    private Producto buscar(String codigo) {
        return repositorio.findByCodigo(codigo).orElseThrow(() -> new ProductoNoEncontradoException(codigo));
    }
}
