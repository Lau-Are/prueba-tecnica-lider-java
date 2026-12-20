package com.banco.solicitudes.infrastructure.web;

import com.banco.solicitudes.application.SolicitudService;
import com.banco.solicitudes.application.dto.CrearSolicitudRequest;
import com.banco.solicitudes.application.dto.PaginaResponse;
import com.banco.solicitudes.application.dto.SolicitudResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/solicitudes")
@Validated
@Tag(name = "Solicitudes")
public class SolicitudController {

    private final SolicitudService servicio;

    public SolicitudController(SolicitudService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @Operation(summary = "Crear solicitud de apertura (queda PENDIENTE o RECHAZADA con motivo)")
    public ResponseEntity<SolicitudResponse> crear(@Valid @RequestBody CrearSolicitudRequest req) {
        SolicitudResponse creada = servicio.crear(req);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(ubicacion).body(creada);
    }

    @PatchMapping("/{id}/aprobar")
    @Operation(summary = "Aprobar una solicitud pendiente (acción del asesor)")
    public SolicitudResponse aprobar(@PathVariable UUID id) {
        return servicio.aprobar(id);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar una solicitud por id")
    public SolicitudResponse obtener(@PathVariable UUID id) {
        return servicio.obtener(id);
    }

    @GetMapping
    @Operation(summary = "Listar las solicitudes de un cliente")
    public PaginaResponse<SolicitudResponse> listarPorCliente(
            @RequestParam @Pattern(regexp = "^[0-9]{5,15}$", message = "debe tener entre 5 y 15 dígitos")
            String documentoCliente,
            @PageableDefault(size = 20, sort = "fechaCreacion", direction = Sort.Direction.DESC) Pageable pageable) {
        return servicio.listarPorCliente(documentoCliente, pageable);
    }
}
