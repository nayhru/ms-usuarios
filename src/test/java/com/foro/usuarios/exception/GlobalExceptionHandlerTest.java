package com.foro.usuarios.exception;

import com.foro.usuarios.dto.ErrorResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.sql.SQLIntegrityConstraintViolationException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler manejador = new GlobalExceptionHandler();

    private MockHttpServletRequest solicitud;

    @BeforeEach
    void configurar() {
        solicitud = new MockHttpServletRequest("POST", "/api/usuarios");
    }

    private static void verificar(ResponseEntity<ErrorResponse> respuesta, HttpStatus estado, String mensaje) {
        assertEquals(estado, respuesta.getStatusCode());
        ErrorResponse cuerpo = respuesta.getBody();
        assertNotNull(cuerpo);
        assertEquals(estado.value(), cuerpo.estado());
        assertEquals(estado.getReasonPhrase(), cuerpo.error());
        assertEquals(mensaje, cuerpo.mensaje());
        assertEquals("/api/usuarios", cuerpo.ruta());
        assertNotNull(cuerpo.fecha());
        assertNull(cuerpo.detalles());
    }

    @Test
    @DisplayName("RecursoNoEncontradoException se traduce a 404")
    void recursoNoEncontradoEs404() {
        verificar(manejador.noEncontrado(new RecursoNoEncontradoException("No existe"), solicitud),
                HttpStatus.NOT_FOUND, "No existe");
    }

    @Test
    @DisplayName("SolicitudInvalidaException se traduce a 400")
    void solicitudInvalidaEs400() {
        verificar(manejador.solicitudInvalida(new SolicitudInvalidaException("Codigo vencido"), solicitud),
                HttpStatus.BAD_REQUEST, "Codigo vencido");
    }

    @Test
    @DisplayName("ConflictoException se traduce a 409")
    void conflictoEs409() {
        verificar(manejador.conflicto(new ConflictoException("Duplicado"), solicitud), HttpStatus.CONFLICT, "Duplicado");
    }

    @Test
    @DisplayName("AccesoDenegadoException se traduce a 403")
    void accesoDenegadoEs403() {
        verificar(manejador.accesoDenegado(new AccesoDenegadoException("Prohibido"), solicitud),
                HttpStatus.FORBIDDEN, "Prohibido");
    }

    @Test
    @DisplayName("CredencialesInvalidasException se traduce a 401")
    void credencialesInvalidasEs401() {
        verificar(manejador.credenciales(new CredencialesInvalidasException("Usuario o clave incorrectos"), solicitud),
                HttpStatus.UNAUTHORIZED, "Usuario o clave incorrectos");
    }

    @Test
    @DisplayName("Una ruta inexistente se traduce a 404 con mensaje propio")
    void rutaInexistenteEs404() {
        NoResourceFoundException ex = new NoResourceFoundException(HttpMethod.GET, "/api/nada", "api/nada");

        verificar(manejador.rutaInexistente(ex, solicitud), HttpStatus.NOT_FOUND, "La ruta solicitada no existe");
    }

    @Test
    @DisplayName("Un metodo no soportado se traduce a 405 indicando el metodo")
    void metodoNoPermitidoEs405() {
        verificar(manejador.metodoNoPermitido(new HttpRequestMethodNotSupportedException("PATCH"), solicitud),
                HttpStatus.METHOD_NOT_ALLOWED, "El metodo PATCH no esta permitido en esta ruta");
    }

    @Test
    @DisplayName("Una restriccion de base de datos se traduce a 409 sin exponer el detalle tecnico")
    void restriccionDeBaseDeDatosEs409() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException("violacion",
                new SQLIntegrityConstraintViolationException("ORA-00001: restriccion unica violada"));

        verificar(manejador.integridad(ex, solicitud), HttpStatus.CONFLICT,
                "La operacion viola una restriccion de la base de datos");
    }

    @Test
    @DisplayName("Cualquier otro error se traduce a 500 con un mensaje generico")
    void errorInesperadoEs500() {
        verificar(manejador.general(new IllegalStateException("Falta el rol USUARIO"), solicitud),
                HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrio un error interno en el servidor");
    }
}
