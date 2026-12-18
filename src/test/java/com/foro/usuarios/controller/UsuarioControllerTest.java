package com.foro.usuarios.controller;

import com.foro.usuarios.dto.UsuarioRequest;
import com.foro.usuarios.dto.UsuarioResponse;
import com.foro.usuarios.dto.UsuarioUpdateRequest;
import com.foro.usuarios.exception.AccesoDenegadoException;
import com.foro.usuarios.exception.ConflictoException;
import com.foro.usuarios.exception.GlobalExceptionHandler;
import com.foro.usuarios.service.UsuarioService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UsuarioControllerTest {

    @Mock
    private UsuarioService usuarioService;

    @InjectMocks
    private UsuarioController usuarioController;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        // El resolver entrega el Jwt de la sesion como hace Spring Security en la aplicacion
        mockMvc = MockMvcBuilders.standaloneSetup(usuarioController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void limpiarSesion() {
        SecurityContextHolder.clearContext();
    }

    private static Jwt iniciarSesion(long id, String rol) {
        Jwt token = Jwt.withTokenValue("token").header("alg", "HS256")
                .subject("usuario" + id).claim("uid", id).claim("rol", rol).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(token));
        return token;
    }

    private static UsuarioResponse respuesta(long id, String nombreUsuario, String rol) {
        return new UsuarioResponse(id, nombreUsuario, nombreUsuario + "@foro.cl", "Nombre " + nombreUsuario, true,
                LocalDateTime.of(2026, 11, 2, 10, 30), rol);
    }

    @Test
    @DisplayName("GET /api/usuarios responde 200 con la lista filtrada por rol")
    void listarUsuariosResponde200() throws Exception {
        iniciarSesion(1, "ADMIN");
        when(usuarioService.getAllUsuarios("MODERADOR")).thenReturn(List.of(respuesta(2, "moderador", "MODERADOR")));

        mockMvc.perform(get("/api/usuarios").param("rol", "MODERADOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombreUsuario").value("moderador"))
                .andExpect(jsonPath("$[0].rol").value("MODERADOR"));
    }

    @Test
    @DisplayName("GET /api/usuarios/{id} entrega al servicio el token de quien consulta")
    void obtenerUsuarioResponde200() throws Exception {
        Jwt token = iniciarSesion(3, "USUARIO");
        when(usuarioService.getUsuarioById(3L, token)).thenReturn(respuesta(3, "camila", "USUARIO"));

        mockMvc.perform(get("/api/usuarios/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.correo").value("camila@foro.cl"))
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    @DisplayName("GET /api/usuarios/{id} de una cuenta ajena responde 403")
    void obtenerCuentaAjenaResponde403() throws Exception {
        Jwt token = iniciarSesion(3, "USUARIO");
        when(usuarioService.getUsuarioById(1L, token))
                .thenThrow(new AccesoDenegadoException("Solo puedes operar sobre tu propia cuenta"));

        mockMvc.perform(get("/api/usuarios/1"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.estado").value(403))
                .andExpect(jsonPath("$.mensaje").value("Solo puedes operar sobre tu propia cuenta"));
    }

    @Test
    @DisplayName("POST /api/usuarios sin sesion registra al usuario y responde 201")
    void registroPublicoResponde201() throws Exception {
        UsuarioRequest datos = new UsuarioRequest("nuevo", "nuevo@foro.cl", "Clave2026*", "Nuevo Usuario", null);
        when(usuarioService.createUsuario(eq(datos), isNull())).thenReturn(respuesta(20, "nuevo", "USUARIO"));

        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreUsuario\":\"nuevo\",\"correo\":\"nuevo@foro.cl\",\"clave\":\"Clave2026*\","
                                + "\"nombreCompleto\":\"Nuevo Usuario\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(20))
                .andExpect(jsonPath("$.rol").value("USUARIO"));
    }

    @Test
    @DisplayName("POST /api/usuarios con datos invalidos responde 400 con el detalle")
    void registroConDatosInvalidosResponde400() throws Exception {
        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreUsuario\":\"a\",\"correo\":\"x\",\"clave\":\"123\",\"nombreCompleto\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.nombreUsuario").exists())
                .andExpect(jsonPath("$.detalles.correo").value("El correo no tiene un formato valido"))
                .andExpect(jsonPath("$.detalles.clave").value("La clave debe tener entre 8 y 60 caracteres"))
                .andExpect(jsonPath("$.detalles.nombreCompleto").value("El nombre completo es obligatorio"));
    }

    @Test
    @DisplayName("POST /api/usuarios con nombre de usuario repetido responde 409")
    void registroDuplicadoResponde409() throws Exception {
        when(usuarioService.createUsuario(any(), isNull()))
                .thenThrow(new ConflictoException("El nombre de usuario admin ya esta en uso"));

        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreUsuario\":\"admin\",\"correo\":\"otro@foro.cl\",\"clave\":\"Clave2026*\","
                                + "\"nombreCompleto\":\"Otro\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("El nombre de usuario admin ya esta en uso"));
    }

    @Test
    @DisplayName("PUT /api/usuarios/{id} responde 200 con el usuario actualizado")
    void actualizarUsuarioResponde200() throws Exception {
        Jwt token = iniciarSesion(1, "ADMIN");
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("camila@foro.cl", "Camila Rojas", null, 2L, false, null);
        when(usuarioService.updateUsuario(3L, datos, token)).thenReturn(respuesta(3, "camila", "MODERADOR"));

        mockMvc.perform(put("/api/usuarios/3").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"camila@foro.cl\",\"nombreCompleto\":\"Camila Rojas\",\"rolId\":2,"
                                + "\"activo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("MODERADOR"));
    }

    @Test
    @DisplayName("PUT /api/usuarios/{id} cambiando el rol sin ser ADMIN responde 403")
    void actualizarRolSinSerAdminResponde403() throws Exception {
        Jwt token = iniciarSesion(3, "USUARIO");
        when(usuarioService.updateUsuario(eq(3L), any(), eq(token)))
                .thenThrow(new AccesoDenegadoException("Solo un ADMIN puede cambiar el rol o el estado de un usuario"));

        mockMvc.perform(put("/api/usuarios/3").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"camila@foro.cl\",\"nombreCompleto\":\"Camila\",\"rolId\":1}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    @DisplayName("DELETE /api/usuarios/{id} responde 204")
    void eliminarUsuarioResponde204() throws Exception {
        Jwt token = iniciarSesion(3, "USUARIO");

        mockMvc.perform(delete("/api/usuarios/3"))
                .andExpect(status().isNoContent());
        verify(usuarioService).deleteUsuario(3L, token);
    }

    @Test
    @DisplayName("DELETE /api/usuarios/{id} de una cuenta ajena responde 403")
    void eliminarCuentaAjenaResponde403() throws Exception {
        Jwt token = iniciarSesion(3, "USUARIO");
        doThrow(new AccesoDenegadoException("Solo puedes operar sobre tu propia cuenta"))
                .when(usuarioService).deleteUsuario(1L, token);

        mockMvc.perform(delete("/api/usuarios/1"))
                .andExpect(status().isForbidden());
    }
}
