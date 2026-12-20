package com.banco.productos.application;

import com.banco.productos.application.dto.FiltroProductos;
import com.banco.productos.domain.model.Producto;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Construye la consulta dinámica según los filtros que lleguen (patrón Specification). */
final class ProductoEspecificaciones {

    private ProductoEspecificaciones() {
    }

    static Specification<Producto> desde(FiltroProductos filtro) {
        return (root, query, cb) -> {
            List<Predicate> predicados = new ArrayList<>();
            if (filtro.tipo() != null) {
                predicados.add(cb.equal(root.get("tipo"), filtro.tipo()));
            }
            if (filtro.estado() != null) {
                predicados.add(cb.equal(root.get("estado"), filtro.estado()));
            }
            if (filtro.tasaMin() != null) {
                predicados.add(cb.greaterThanOrEqualTo(root.<BigDecimal>get("tasaInteres"), filtro.tasaMin()));
            }
            if (filtro.tasaMax() != null) {
                predicados.add(cb.lessThanOrEqualTo(root.<BigDecimal>get("tasaInteres"), filtro.tasaMax()));
            }
            return cb.and(predicados.toArray(Predicate[]::new));
        };
    }
}
