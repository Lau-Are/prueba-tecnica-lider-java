package com.banco.solicitudes.infrastructure.web;

import com.banco.solicitudes.application.SolicitudService;
import com.banco.solicitudes.application.dto.SolicitudResponse;
import com.banco.solicitudes.domain.exception.ServicioProductosNoDisponibleException;
import com.banco.solicitudes.domain.exception.SolicitudDuplicadaException;
import com.banco.solicitudes.domain.model.EstadoSolicitud;
import com.banco.solicitudes.domain.model.Moneda;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SolicitudController.class)
class SolicitudControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private SolicitudService servicio;

    private static final String CUERPO = """
            {"documentoCliente":"1020304050","codigoProducto":"CDT-360","montoInicial":1000000,"moneda":"COP"}
            """;

    @Test
    void crea201() throws Exception {
        UUID id = UUID.randomUUID();
        when(servicio.crear(any())).thenReturn(new SolicitudResponse(id, "1020304050", "CDT-360",
                new BigDecimal("1000000"), Moneda.COP, EstadoSolicitud.PENDIENTE, null, Instant.now(), Instant.now()));

        mvc.perform(post("/api/v1/solicitudes").contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.id").value(id.toString()));
    }

    @Test
    void productosCaidoDevuelve503ConRetryAfter() throws Exception {
        when(servicio.crear(any())).thenThrow(new ServicioProductosNoDisponibleException("no disponible", null));

        mvc.perform(post("/api/v1/solicitudes").contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "30"))
                .andExpect(jsonPath("$.title").value("Servicio temporalmente no disponible"));
    }

    @Test
    void duplicadaDevuelve409() throws Exception {
        when(servicio.crear(any())).thenThrow(new SolicitudDuplicadaException("1020304050", "CDT-360"));

        mvc.perform(post("/api/v1/solicitudes").contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isConflict());
    }

    @Test
    void validaElCuerpo() throws Exception {
        String invalido = """
                {"documentoCliente":"abc","codigoProducto":"","montoInicial":-5,"moneda":"COP"}
                """;
        mvc.perform(post("/api/v1/solicitudes").contentType(MediaType.APPLICATION_JSON).content(invalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.documentoCliente").exists())
                .andExpect(jsonPath("$.errores.montoInicial").exists());
    }

    @Test
    void idQueNoEsUuidDevuelve400() throws Exception {
        mvc.perform(get("/api/v1/solicitudes/no-es-uuid"))
                .andExpect(status().isBadRequest());
    }
}
