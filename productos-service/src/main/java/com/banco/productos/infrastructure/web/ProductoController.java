package com.banco.productos.infrastructure.web;

import com.banco.productos.application.ProductoService;
import com.banco.productos.application.dto.ActualizarProductoRequest;
import com.banco.productos.application.dto.CrearProductoRequest;
import com.banco.productos.application.dto.FiltroProductos;
import com.banco.productos.application.dto.PaginaResponse;
import com.banco.productos.application.dto.ProductoResponse;
import com.banco.productos.domain.model.EstadoProducto;
import com.banco.productos.domain.model.TipoProducto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Productos")
public class ProductoController {

    private final ProductoService servicio;

    public ProductoController(ProductoService servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/productos")
    @Operation(summary = "Registrar un producto")
    public ResponseEntity<ProductoResponse> crear(@Valid @RequestBody CrearProductoRequest req) {
        ProductoResponse creado = servicio.crear(req);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{codigo}").buildAndExpand(creado.codigo()).toUri();
        return ResponseEntity.created(ubicacion).body(creado);
    }

    @GetMapping("/productos/{codigo}")
    @Operation(summary = "Consultar un producto por código (con caché)")
    public ProductoResponse obtener(@PathVariable String codigo) {
        return servicio.obtenerPorCodigo(codigo);
    }

    @GetMapping("/productos")
    @Operation(summary = "Listar productos (uso interno) con paginación y filtros")
    public PaginaResponse<ProductoResponse> listar(
            @RequestParam(required = false) TipoProducto tipo,
            @RequestParam(required = false) EstadoProducto estado,
            @RequestParam(required = false) BigDecimal tasaMin,
            @RequestParam(required = false) BigDecimal tasaMax,
            @PageableDefault(size = 20, sort = "codigo", direction = Sort.Direction.ASC) Pageable pageable) {
        return servicio.listar(new FiltroProductos(tipo, estado, tasaMin, tasaMax), pageable);
    }

    @GetMapping("/catalogo")
    @Operation(summary = "Catálogo para la app de clientes: solo productos activos")
    public PaginaResponse<ProductoResponse> catalogo(
            @RequestParam(required = false) TipoProducto tipo,
            @RequestParam(required = false) BigDecimal tasaMin,
            @RequestParam(required = false) BigDecimal tasaMax,
            @PageableDefault(size = 20, sort = "codigo", direction = Sort.Direction.ASC) Pageable pageable) {
        return servicio.listar(new FiltroProductos(tipo, EstadoProducto.ACTIVO, tasaMin, tasaMax), pageable);
    }

    @PutMapping("/productos/{codigo}")
    @Operation(summary = "Actualizar un producto (el código no se modifica)")
    public ProductoResponse actualizar(@PathVariable String codigo, @Valid @RequestBody ActualizarProductoRequest req) {
        return servicio.actualizar(codigo, req);
    }

    @PatchMapping("/productos/{codigo}/desactivar")
    @Operation(summary = "Desactivar un producto (borrado lógico) y publicar el evento")
    public ProductoResponse desactivar(@PathVariable String codigo) {
        return servicio.desactivar(codigo);
    }

    @PatchMapping("/productos/{codigo}/activar")
    @Operation(summary = "Reactivar un producto")
    public ProductoResponse activar(@PathVariable String codigo) {
        return servicio.activar(codigo);
    }
}
