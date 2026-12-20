package com.banco.solicitudes.application;

import com.banco.solicitudes.application.dto.CrearSolicitudRequest;
import com.banco.solicitudes.application.dto.SolicitudResponse;
import com.banco.solicitudes.application.port.ProductoClient;
import com.banco.solicitudes.application.port.SolicitudRepository;
import com.banco.solicitudes.domain.exception.EstadoInvalidoException;
import com.banco.solicitudes.domain.exception.ServicioProductosNoDisponibleException;
import com.banco.solicitudes.domain.exception.SolicitudDuplicadaException;
import com.banco.solicitudes.domain.model.EstadoSolicitud;
import com.banco.solicitudes.domain.model.Moneda;
import com.banco.solicitudes.domain.model.ProductoInfo;
import com.banco.solicitudes.domain.model.ReglasApertura;
import com.banco.solicitudes.domain.model.Solicitud;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Aquí el mock de ProductoClient simula las respuestas del microservicio de productos. */
@ExtendWith(MockitoExtension.class)
class SolicitudServiceTest {

    @Mock
    private SolicitudRepository repositorio;
    @Mock
    private ProductoClient productoClient;
    @InjectMocks
    private SolicitudService servicio;

    private static final ProductoInfo CDT_ACTIVO =
            new ProductoInfo("CDT-360", "ACTIVO", Moneda.COP, new BigDecimal("1000000"));

    private CrearSolicitudRequest solicitud(String monto, Moneda moneda) {
        return new CrearSolicitudRequest("1020304050", "CDT-360", new BigDecimal(monto), moneda);
    }

    private void guardarDevuelveLoMismo() {
        when(repositorio.saveAndFlush(any(Solicitud.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("Queda PENDIENTE si el producto existe, está activo, coincide la moneda y cubre el mínimo")
    void quedaPendiente() {
        when(productoClient.consultar("CDT-360")).thenReturn(Optional.of(CDT_ACTIVO));
        guardarDevuelveLoMismo();

        SolicitudResponse resp = servicio.crear(solicitud("1000000", Moneda.COP));

        assertThat(resp.estado()).isEqualTo(EstadoSolicitud.PENDIENTE);
        assertThat(resp.motivoRechazo()).isNull();
    }

    @Test
    @DisplayName("Queda RECHAZADA con motivo si no cubre el monto mínimo")
    void quedaRechazadaPorMonto() {
        when(productoClient.consultar("CDT-360")).thenReturn(Optional.of(CDT_ACTIVO));
        guardarDevuelveLoMismo();

        SolicitudResponse resp = servicio.crear(solicitud("500", Moneda.COP));

        assertThat(resp.estado()).isEqualTo(EstadoSolicitud.RECHAZADA);
        assertThat(resp.motivoRechazo()).contains("monto mínimo");
    }

    @Test
    @DisplayName("Queda RECHAZADA si productos responde 404 (producto inexistente)")
    void quedaRechazadaSiNoExiste() {
        when(productoClient.consultar("CDT-360")).thenReturn(Optional.empty());
        guardarDevuelveLoMismo();

        assertThat(servicio.crear(solicitud("1000000", Moneda.COP)).motivoRechazo())
                .isEqualTo(ReglasApertura.PRODUCTO_NO_EXISTE);
    }

    @Test
    @DisplayName("Si productos no responde: se propaga 503 y NO se guarda nada")
    void productosCaidoNoGuarda() {
        when(productoClient.consultar("CDT-360"))
                .thenThrow(new ServicioProductosNoDisponibleException("caído", null));

        assertThatThrownBy(() -> servicio.crear(solicitud("1000000", Moneda.COP)))
                .isInstanceOf(ServicioProductosNoDisponibleException.class);
        verify(repositorio, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("No permite dos pendientes del mismo producto para el mismo cliente")
    void rechazaDuplicada() {
        when(repositorio.existsByDocumentoClienteAndCodigoProductoAndEstado(
                "1020304050", "CDT-360", EstadoSolicitud.PENDIENTE)).thenReturn(true);

        assertThatThrownBy(() -> servicio.crear(solicitud("1000000", Moneda.COP)))
                .isInstanceOf(SolicitudDuplicadaException.class);
        verify(productoClient, never()).consultar(anyString());
    }

    @Test
    @DisplayName("Si dos peticiones iguales llegan a la vez, el índice único de la BD decide (409)")
    void carreraDuplicada() {
        when(productoClient.consultar("CDT-360")).thenReturn(Optional.of(CDT_ACTIVO));
        when(repositorio.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk"));

        assertThatThrownBy(() -> servicio.crear(solicitud("1000000", Moneda.COP)))
                .isInstanceOf(SolicitudDuplicadaException.class);
    }

    @Test
    void apruebaPendienteConProductoActivo() {
        Solicitud s = Solicitud.nueva("1020304050", "CDT-360", new BigDecimal("1000000"), Moneda.COP);
        when(repositorio.findById(s.getId())).thenReturn(Optional.of(s));
        when(productoClient.consultar("CDT-360")).thenReturn(Optional.of(CDT_ACTIVO));
        guardarDevuelveLoMismo();

        assertThat(servicio.aprobar(s.getId()).estado()).isEqualTo(EstadoSolicitud.APROBADA);
    }

    @Test
    @DisplayName("Al aprobar, si el producto ya está inactivo, se rechaza con 'producto desactivado'")
    void aprobarProductoInactivoRechaza() {
        Solicitud s = Solicitud.nueva("1020304050", "CDT-360", new BigDecimal("1000000"), Moneda.COP);
        when(repositorio.findById(s.getId())).thenReturn(Optional.of(s));
        when(productoClient.consultar("CDT-360"))
                .thenReturn(Optional.of(new ProductoInfo("CDT-360", "INACTIVO", Moneda.COP, BigDecimal.ZERO)));
        guardarDevuelveLoMismo();

        SolicitudResponse resp = servicio.aprobar(s.getId());

        assertThat(resp.estado()).isEqualTo(EstadoSolicitud.RECHAZADA);
        assertThat(resp.motivoRechazo()).isEqualTo(ReglasApertura.PRODUCTO_DESACTIVADO);
    }

    @Test
    @DisplayName("Al aprobar, si productos no responde, la solicitud sigue PENDIENTE (no se aprueba por error)")
    void aprobarConProductosCaidoNoCambiaNada() {
        Solicitud s = Solicitud.nueva("1020304050", "CDT-360", new BigDecimal("1000000"), Moneda.COP);
        when(repositorio.findById(s.getId())).thenReturn(Optional.of(s));
        when(productoClient.consultar("CDT-360"))
                .thenThrow(new ServicioProductosNoDisponibleException("caído", null));

        assertThatThrownBy(() -> servicio.aprobar(s.getId()))
                .isInstanceOf(ServicioProductosNoDisponibleException.class);
        assertThat(s.getEstado()).isEqualTo(EstadoSolicitud.PENDIENTE);
        verify(repositorio, never()).saveAndFlush(any());
    }

    @Test
    void noApruebaSiNoEstaPendiente() {
        Solicitud s = Solicitud.nueva("1020304050", "CDT-360", BigDecimal.ONE, Moneda.COP);
        s.rechazar("x");
        when(repositorio.findById(s.getId())).thenReturn(Optional.of(s));

        assertThatThrownBy(() -> servicio.aprobar(s.getId())).isInstanceOf(EstadoInvalidoException.class);
        verify(productoClient, never()).consultar(anyString());
    }
}
