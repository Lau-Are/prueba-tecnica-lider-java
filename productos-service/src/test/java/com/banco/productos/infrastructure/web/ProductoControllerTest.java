package com.banco.productos.infrastructure.web;

import com.banco.productos.application.ProductoService;
import com.banco.productos.application.dto.ProductoResponse;
import com.banco.productos.domain.exception.EstadoInvalidoException;
import com.banco.productos.domain.exception.ProductoNoEncontradoException;
import com.banco.productos.domain.model.EstadoProducto;
import com.banco.productos.domain.model.Moneda;
import com.banco.productos.domain.model.TipoProducto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductoController.class)
class ProductoControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private ProductoService servicio;

    private static final String CUERPO_VALIDO = """
            {"codigo":"AHO-9","nombre":"Ahorros","tipo":"CUENTA_AHORROS","descripcion":"x",
             "tasaInteres":1.5,"montoMinimo":0,"moneda":"COP"}
            """;

    @Test
    void creaYDevuelve201ConLocation() throws Exception {
        when(servicio.crear(any())).thenReturn(new ProductoResponse("AHO-9", "Ahorros",
                TipoProducto.CUENTA_AHORROS, "x", new BigDecimal("1.5"), BigDecimal.ZERO, Moneda.COP,
                EstadoProducto.ACTIVO, Instant.now(), Instant.now()));

        mvc.perform(post("/api/v1/productos").contentType(MediaType.APPLICATION_JSON).content(CUERPO_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/api/v1/productos/AHO-9")))
                .andExpect(header().exists(CorrelationIdFilter.HEADER))
                .andExpect(jsonPath("$.estado").value("ACTIVO"));
    }

    @Test
    void devuelve400ConCamposInvalidos() throws Exception {
        String invalido = """
                {"codigo":"","nombre":"","tipo":"CDT","tasaInteres":150,"montoMinimo":-1,"moneda":"COP"}
                """;
        mvc.perform(post("/api/v1/productos").contentType(MediaType.APPLICATION_JSON).content(invalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.tasaInteres").exists())
                .andExpect(jsonPath("$.errores.montoMinimo").exists());
    }

    @Test
    void devuelve400SiElTipoNoExiste() throws Exception {
        String invalido = CUERPO_VALIDO.replace("CUENTA_AHORROS", "LEASING");
        mvc.perform(post("/api/v1/productos").contentType(MediaType.APPLICATION_JSON).content(invalido))
                .andExpect(status().isBadRequest());
    }

    @Test
    void devuelve404SiNoExiste() throws Exception {
        when(servicio.obtenerPorCodigo("NO")).thenThrow(new ProductoNoEncontradoException("NO"));
        mvc.perform(get("/api/v1/productos/NO"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Producto no encontrado"));
    }

    @Test
    void devuelve409AlActualizarInactivo() throws Exception {
        when(servicio.actualizar(eq("CC-1"), any())).thenThrow(new EstadoInvalidoException("inactivo"));
        String cuerpo = """
                {"nombre":"X","tipo":"CUENTA_CORRIENTE","tasaInteres":1,"montoMinimo":0,"moneda":"COP"}
                """;
        mvc.perform(put("/api/v1/productos/CC-1").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isConflict());
    }
}
