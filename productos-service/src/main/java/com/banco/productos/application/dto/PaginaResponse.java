package com.banco.productos.application.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/** Respuesta paginada estable (no expone la estructura interna de Spring Data). */
public record PaginaResponse<T>(List<T> contenido, int pagina, int tamano, long totalElementos, int totalPaginas) {

    public static <T> PaginaResponse<T> de(Page<T> page) {
        return new PaginaResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
