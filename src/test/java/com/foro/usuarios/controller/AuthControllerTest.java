package com.foro.usuarios.controller;

import com.foro.usuarios.dto.LoginRequest;
import com.foro.usuarios.dto.LoginResponse;
import com.foro.usuarios.dto.MensajeResponse;
import com.foro.usuarios.dto.RecuperarRequest;
import com.foro.usuarios.dto.RecuperarResponse;
import com.foro.usuarios.dto.RestablecerRequest;
import com.foro.usuarios.exception.CredencialesInvalidasException;
import com.foro.usuarios.exception.GlobalExceptionHandler;
import com.foro.usuarios.exception.RecursoNoEncontradoException;
import com.foro.usuarios.exception.SolicitudInvalidaException;
import com.foro.usuarios.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;

    @InjectMocks
    private AuthController authController;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(authController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/auth/login con credenciales validas responde 200 con el token")
    void loginCorrectoResponde200() throws Exception {
        when(authService.login(new LoginRequest("camila.rojas", "Usuario2026*")))
                .thenReturn(new LoginResponse("token-firmado", "Bearer", 120, 3L, "camila.rojas", "USUARIO"));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreUsuario\":\"camila.rojas\",\"clave\":\"Usuario2026*\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("token-firmado"))
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expiraEnMinutos").value(120))
                .andExpect(jsonPath("$.usuarioId").value(3))
                .andExpect(jsonPath("$.rol").value("USUARIO"));
    }

    @Test
    @DisplayName("POST /api/auth/login sin datos responde 400 con el detalle de cada campo")
    void loginSinDatosResponde400() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreUsuario\":\"\",\"clave\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.estado").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.mensaje").value("Los datos enviados no son validos"))
                .andExpect(jsonPath("$.ruta").value("/api/auth/login"))
                .andExpect(jsonPath("$.detalles.nombreUsuario").value("El nombre de usuario o correo es obligatorio"))
                .andExpect(jsonPath("$.detalles.clave").value("La clave es obligatoria"));
        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("POST /api/auth/login con clave incorrecta responde 401")
    void loginConClaveIncorrectaResponde401() throws Exception {
        when(authService.login(any())).thenThrow(new CredencialesInvalidasException("Usuario o clave incorrectos"));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreUsuario\":\"camila.rojas\",\"clave\":\"Mala1234*\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.estado").value(401))
                .andExpect(jsonPath("$.mensaje").value("Usuario o clave incorrectos"))
                .andExpect(jsonPath("$.detalles").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/auth/login con un JSON mal formado responde 400")
    void loginConJsonMalFormadoResponde400() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreUsuario\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El cuerpo de la solicitud no es un JSON valido"));
        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("POST /api/auth/recuperar con correo registrado responde 200 con el codigo")
    void recuperarResponde200() throws Exception {
        when(authService.recuperar(new RecuperarRequest("camila.rojas@foro.cl")))
                .thenReturn(new RecuperarResponse("Te enviamos un codigo", "123456", 15));

        mockMvc.perform(post("/api/auth/recuperar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"camila.rojas@foro.cl\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("123456"))
                .andExpect(jsonPath("$.expiraEnMinutos").value(15));
    }

    @Test
    @DisplayName("POST /api/auth/recuperar con correo desconocido responde 404")
    void recuperarConCorreoDesconocidoResponde404() throws Exception {
        when(authService.recuperar(any()))
                .thenThrow(new RecursoNoEncontradoException("No hay ninguna cuenta registrada con el correo nadie@foro.cl"));

        mockMvc.perform(post("/api/auth/recuperar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"nadie@foro.cl\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.estado").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    @DisplayName("POST /api/auth/recuperar con un correo mal escrito responde 400")
    void recuperarConCorreoInvalidoResponde400() throws Exception {
        mockMvc.perform(post("/api/auth/recuperar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"no-es-correo\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.correo").value("El correo no tiene un formato valido"));
    }

    @Test
    @DisplayName("POST /api/auth/restablecer con codigo vigente responde 200")
    void restablecerResponde200() throws Exception {
        when(authService.restablecer(new RestablecerRequest("camila.rojas@foro.cl", "123456", "Nueva2026*")))
                .thenReturn(new MensajeResponse("Tu clave fue actualizada. Ya puedes iniciar sesion"));

        mockMvc.perform(post("/api/auth/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"camila.rojas@foro.cl\",\"codigo\":\"123456\",\"nuevaClave\":\"Nueva2026*\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").value("Tu clave fue actualizada. Ya puedes iniciar sesion"));
    }

    @Test
    @DisplayName("POST /api/auth/restablecer con un codigo que no tiene 6 digitos responde 400")
    void restablecerConCodigoMalFormadoResponde400() throws Exception {
        mockMvc.perform(post("/api/auth/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"camila.rojas@foro.cl\",\"codigo\":\"12ab\",\"nuevaClave\":\"corta\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.codigo").value("El codigo debe tener 6 digitos"))
                .andExpect(jsonPath("$.detalles.nuevaClave").value("La clave debe tener entre 8 y 60 caracteres"));
        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("POST /api/auth/restablecer con codigo vencido responde 400 con el mensaje del negocio")
    void restablecerConCodigoVencidoResponde400() throws Exception {
        when(authService.restablecer(any()))
                .thenThrow(new SolicitudInvalidaException("El codigo no es valido o ya vencio. Pide uno nuevo"));

        mockMvc.perform(post("/api/auth/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"camila.rojas@foro.cl\",\"codigo\":\"123456\",\"nuevaClave\":\"Nueva2026*\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El codigo no es valido o ya vencio. Pide uno nuevo"));
    }
}
