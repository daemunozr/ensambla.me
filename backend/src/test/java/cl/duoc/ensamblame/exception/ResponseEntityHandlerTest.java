package cl.duoc.ensamblame.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import cl.duoc.ensamblame.dto.response.ErrorResponse;
import java.sql.SQLException;
import java.util.List;
import org.hibernate.exception.SnapshotIsolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.resource.NoResourceFoundException;

class ResponseEntityHandlerTest {

    private final ResponseEntityHandler handler = new ResponseEntityHandler();

    private final WebRequest peticion = new ServletWebRequest(new MockHttpServletRequest());

    private ErrorResponse cuerpoDe(ResponseEntity<Object> respuesta) {
        return (ErrorResponse) respuesta.getBody();
    }

    @Test
    void recursoNoEncontradoResponde404ConElMensaje() {
        ResponseEntity<Object> respuesta = handler.handleNoEncontrado(
                new RecursoNoEncontradoException("No existe el producto X-1."));

        assertEquals(HttpStatus.NOT_FOUND, respuesta.getStatusCode());
        assertEquals(404, cuerpoDe(respuesta).estado());
        assertEquals("No existe el producto X-1.", cuerpoDe(respuesta).mensaje());
        assertNotNull(cuerpoDe(respuesta).fecha());
    }

    @Test
    void reglaDeNegocioResponde409() {
        ResponseEntity<Object> respuesta = handler.handleReglaNegocio(
                new ReglaNegocioException("Ya existe un producto con el codigo X-1."));

        assertEquals(HttpStatus.CONFLICT, respuesta.getStatusCode());
        assertEquals("Ya existe un producto con el codigo X-1.", cuerpoDe(respuesta).mensaje());
        assertNull(cuerpoDe(respuesta).errores());
    }

    @Test
    void solicitudInvalidaResponde400() {
        ResponseEntity<Object> respuesta = handler.handleSolicitudInvalida(
                new SolicitudInvalidaException("RUN invalido."));

        assertEquals(HttpStatus.BAD_REQUEST, respuesta.getStatusCode());
        assertEquals("RUN invalido.", cuerpoDe(respuesta).mensaje());
    }

    @Test
    void unaRutaInexistenteResponde404ConElFormatoDeError() {
        ResponseEntity<Object> respuesta = handler.handleNoResourceFoundException(
                new NoResourceFoundException(HttpMethod.GET, "/api/nada", "api/nada"),
                new HttpHeaders(), HttpStatus.NOT_FOUND, null);

        assertEquals(HttpStatus.NOT_FOUND, respuesta.getStatusCode());
        assertEquals(404, cuerpoDe(respuesta).estado());
        assertEquals("No existe la ruta /api/nada.", cuerpoDe(respuesta).mensaje());
    }

    @Test
    void unChoqueDeIntegridadEnLaBaseResponde409SinFiltrarElDetalle() {
        ResponseEntity<Object> respuesta = handler.handleIntegridad(
                new DataIntegrityViolationException("Duplicate entry 'ORD-2026-0004' for key 'PRIMARY'"));

        assertEquals(HttpStatus.CONFLICT, respuesta.getStatusCode());
        assertEquals(409, cuerpoDe(respuesta).estado());
        assertFalse(cuerpoDe(respuesta).mensaje().contains("Duplicate"));
    }

    @Test
    void elChoqueDeInstantaneaDeMariaDbResponde409EnVezDe500SinFiltrarElDetalle() {
        // Hibernate lo lanza como SnapshotIsolationException y Spring lo deja en JpaSystemException.
        JpaSystemException error = new JpaSystemException(new SnapshotIsolationException(
                "could not execute statement",
                new SQLException("Record has changed since last read in table 'boletas'; try restarting transaction"),
                "insert into boletas"));

        ResponseEntity<Object> respuesta = handler.handleChoqueConcurrente(error);

        assertEquals(HttpStatus.CONFLICT, respuesta.getStatusCode());
        assertEquals(409, cuerpoDe(respuesta).estado());
        assertEquals("No se pudo guardar: los datos chocan con otro registro. Intenta de nuevo.",
                cuerpoDe(respuesta).mensaje());
        assertFalse(cuerpoDe(respuesta).mensaje().contains("Record has changed"));
    }

    @Test
    void unBloqueoOUnInterbloqueoResponde409() {
        ResponseEntity<Object> respuesta = handler.handleChoqueConcurrente(new CannotAcquireLockException("deadlock"));

        assertEquals(HttpStatus.CONFLICT, respuesta.getStatusCode());
    }

    @Test
    void unJpaSystemExceptionQueNoEsUnChoqueSigueSiendo500() {
        ResponseEntity<Object> respuesta = handler.handleChoqueConcurrente(
                new JpaSystemException(new RuntimeException("la base se cayo")));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, respuesta.getStatusCode());
        assertFalse(cuerpoDe(respuesta).mensaje().contains("cayo"));
    }

    // Las excepciones de Spring MVC que no se personalizan llegan aqui por handleException, como en la API real.
    // Spring las responde con un ProblemDetail (application/problem+json, detail en ingles): aqui deben salir con
    // el mismo formato que todos los demas errores.

    @Test
    void unMetodoNoPermitidoResponde405ConErrorResponseYConservaLaCabeceraAllow() throws Exception {
        ResponseEntity<Object> respuesta = handler.handleException(
                new HttpRequestMethodNotSupportedException("DELETE", List.of("GET", "POST")), peticion);

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, respuesta.getStatusCode());
        assertEquals(405, cuerpoDe(respuesta).estado());
        assertEquals("Este metodo no esta permitido en la ruta. Metodos permitidos: GET, POST.", cuerpoDe(respuesta).mensaje());
        assertNull(cuerpoDe(respuesta).errores());
        assertNotNull(cuerpoDe(respuesta).fecha());
        assertEquals(List.of(HttpMethod.GET, HttpMethod.POST), List.copyOf(respuesta.getHeaders().getAllow()).stream()
                .sorted().toList());
    }

    @Test
    void unTipoDeContenidoNoSoportadoResponde415SinRepetirLoQueEnvioElCliente() throws Exception {
        ResponseEntity<Object> respuesta = handler.handleException(new HttpMediaTypeNotSupportedException(
                MediaType.TEXT_PLAIN, List.of(MediaType.APPLICATION_JSON), HttpMethod.POST), peticion);

        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, respuesta.getStatusCode());
        assertEquals(415, cuerpoDe(respuesta).estado());
        assertEquals("El tipo de contenido no esta soportado. Usa application/json.", cuerpoDe(respuesta).mensaje());
        assertEquals(List.of(MediaType.APPLICATION_JSON), respuesta.getHeaders().getAccept());
    }

    @Test
    void unaRespuestaQueLaApiNoProduceResponde406() throws Exception {
        ResponseEntity<Object> respuesta = handler.handleException(
                new HttpMediaTypeNotAcceptableException(List.of(MediaType.APPLICATION_JSON)), peticion);

        assertEquals(HttpStatus.NOT_ACCEPTABLE, respuesta.getStatusCode());
        assertEquals(406, cuerpoDe(respuesta).estado());
        assertEquals("La API solo responde application/json.", cuerpoDe(respuesta).mensaje());
    }

    @Test
    void unParametroObligatorioQueFaltaResponde400NombrandoElParametro() throws Exception {
        ResponseEntity<Object> respuesta = handler.handleException(
                new MissingServletRequestParameterException("q", "String"), peticion);

        assertEquals(HttpStatus.BAD_REQUEST, respuesta.getStatusCode());
        assertEquals("Falta el parametro q.", cuerpoDe(respuesta).mensaje());
    }

    @Test
    void unErrorInternoDeSpringResponde500SinFiltrarSuMensaje() throws Exception {
        // El ProblemDetail de Spring copiaba ex.getMessage() al cliente.
        ResponseEntity<Object> respuesta = handler.handleException(
                new HttpMessageNotWritableException("detalle interno: clase com.ejemplo.Secreta"), peticion);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, respuesta.getStatusCode());
        assertEquals("Ocurrio un error en el servidor.", cuerpoDe(respuesta).mensaje());
        assertFalse(cuerpoDe(respuesta).mensaje().contains("Secreta"));
    }

    @Test
    void unaExcepcionCualquieraResponde500SinFiltrarElDetalle() {
        ResponseEntity<Object> respuesta = handler.handleOtros(new IllegalStateException("clave secreta de la base"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, respuesta.getStatusCode());
        assertFalse(cuerpoDe(respuesta).mensaje().contains("secreta"));
    }
}
