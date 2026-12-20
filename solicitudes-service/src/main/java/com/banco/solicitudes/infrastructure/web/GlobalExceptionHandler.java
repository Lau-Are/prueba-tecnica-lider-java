package com.banco.solicitudes.infrastructure.web;

import com.banco.solicitudes.domain.exception.EstadoInvalidoException;
import com.banco.solicitudes.domain.exception.ServicioProductosNoDisponibleException;
import com.banco.solicitudes.domain.exception.SolicitudDuplicadaException;
import com.banco.solicitudes.domain.exception.SolicitudNoEncontradaException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String SEGUNDOS_REINTENTO = "30";

    @ExceptionHandler(SolicitudNoEncontradaException.class)
    ProblemDetail noEncontrada(SolicitudNoEncontradaException e) {
        return problema(HttpStatus.NOT_FOUND, "Solicitud no encontrada", e.getMessage());
    }

    @ExceptionHandler(SolicitudDuplicadaException.class)
    ProblemDetail duplicada(SolicitudDuplicadaException e) {
        return problema(HttpStatus.CONFLICT, "Solicitud duplicada", e.getMessage());
    }

    @ExceptionHandler(EstadoInvalidoException.class)
    ProblemDetail estadoInvalido(EstadoInvalidoException e) {
        return problema(HttpStatus.CONFLICT, "Estado inválido", e.getMessage());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail concurrencia(ObjectOptimisticLockingFailureException e) {
        return problema(HttpStatus.CONFLICT, "Modificación concurrente",
                "La solicitud cambió mientras se procesaba (por ejemplo, el producto fue desactivado). "
                        + "Consúltala de nuevo");
    }

    /** 503 + Retry-After: el cliente sabe que debe reintentar más tarde y que no se guardó nada. */
    @ExceptionHandler(ServicioProductosNoDisponibleException.class)
    ResponseEntity<ProblemDetail> productosNoDisponible(ServicioProductosNoDisponibleException e) {
        ProblemDetail pd = problema(HttpStatus.SERVICE_UNAVAILABLE, "Servicio temporalmente no disponible",
                e.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, SEGUNDOS_REINTENTO)
                .body(pd);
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

    @ExceptionHandler({ConstraintViolationException.class, HandlerMethodValidationException.class})
    ProblemDetail parametroInvalido(Exception e) {
        return problema(HttpStatus.BAD_REQUEST, "Parámetro inválido", "Revisa los parámetros de la petición");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            PropertyReferenceException.class})
    ProblemDetail peticionMalFormada(Exception e) {
        return problema(HttpStatus.BAD_REQUEST, "Petición mal formada",
                "El cuerpo o los parámetros no tienen el formato esperado (revisa tipos, UUID y valores de listas)");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail inesperado(Exception e) {
        if (e instanceof ErrorResponse errorSpring) {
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
