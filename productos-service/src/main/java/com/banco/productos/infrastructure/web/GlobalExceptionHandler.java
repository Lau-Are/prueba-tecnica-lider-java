package com.banco.productos.infrastructure.web;

import com.banco.productos.domain.exception.EstadoInvalidoException;
import com.banco.productos.domain.exception.ProductoDuplicadoException;
import com.banco.productos.domain.exception.ProductoNoEncontradoException;
import com.banco.productos.domain.exception.ReglaNegocioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Map;

/** Traduce excepciones a respuestas RFC 7807 (application/problem+json) con el código HTTP correcto. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ProductoNoEncontradoException.class)
    ProblemDetail noEncontrado(ProductoNoEncontradoException e) {
        return problema(HttpStatus.NOT_FOUND, "Producto no encontrado", e.getMessage());
    }

    @ExceptionHandler(ProductoDuplicadoException.class)
    ProblemDetail duplicado(ProductoDuplicadoException e) {
        return problema(HttpStatus.CONFLICT, "Producto duplicado", e.getMessage());
    }

    @ExceptionHandler(EstadoInvalidoException.class)
    ProblemDetail estadoInvalido(EstadoInvalidoException e) {
        return problema(HttpStatus.CONFLICT, "Estado inválido", e.getMessage());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail concurrencia(ObjectOptimisticLockingFailureException e) {
        return problema(HttpStatus.CONFLICT, "Modificación concurrente",
                "Otro usuario modificó el producto al mismo tiempo; consulta de nuevo e intenta otra vez");
    }

    @ExceptionHandler(ReglaNegocioException.class)
    ProblemDetail reglaNegocio(ReglaNegocioException e) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "Regla de negocio incumplida", e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validacion(MethodArgumentNotValidException e) {
        Map<String, String> errores = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(err -> errores.putIfAbsent(err.getField(), err.getDefaultMessage()));
        ProblemDetail pd = problema(HttpStatus.BAD_REQUEST, "Datos inválidos", "Revisa los campos indicados");
        pd.setProperty("errores", errores);
        return pd;
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            PropertyReferenceException.class})
    ProblemDetail peticionMalFormada(Exception e) {
        return problema(HttpStatus.BAD_REQUEST, "Petición mal formada",
                "El cuerpo o los parámetros no tienen el formato esperado (revisa tipos y valores de listas)");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail inesperado(Exception e) {
        if (e instanceof ErrorResponse errorSpring) {
            // 404 de ruta inexistente, 405 método no permitido, 415, etc.: se respetan sus códigos.
            ProblemDetail pd = errorSpring.getBody();
            pd.setProperty("correlationId", MDC.get(CorrelationIdFilter.MDC_KEY));
            return pd;
        }
        log.error("Error no controlado", e);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno",
                "Ocurrió un error inesperado. Usa el correlationId para rastrearlo");
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalle) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detalle);
        pd.setTitle(titulo);
        pd.setProperty("correlationId", MDC.get(CorrelationIdFilter.MDC_KEY));
        return pd;
    }
}
