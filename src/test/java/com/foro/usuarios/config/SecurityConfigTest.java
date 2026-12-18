package com.foro.usuarios.config;

import com.foro.usuarios.controller.AuthController;
import com.foro.usuarios.controller.RolController;
import com.foro.usuarios.controller.UsuarioController;
import com.foro.usuarios.dto.LoginResponse;
import com.foro.usuarios.dto.UsuarioResponse;
import com.foro.usuarios.exception.GlobalExceptionHandler;
import com.foro.usuarios.service.AuthService;
import com.foro.usuarios.service.RolService;
import com.foro.usuarios.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba las reglas de acceso, el manejo de 401/403 y CORS con la configuracion real de seguridad.
 * Levanta solo un contexto web minimo con los controladores y servicios simulados: no usa base de datos.
 */
@SpringJUnitWebConfig(SecurityConfigTest.ContextoSeguridad.class)
@TestPropertySource(properties = {
        "app.jwt.secreto=clave-de-prueba-unitaria-de-32-bytes-o-mas",
        "app.cors.origenes=http://localhost:4200"
})
class SecurityConfigTest {

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfig.class, JwtConfig.class, AuthController.class, RolController.class,
            UsuarioController.class, GlobalExceptionHandler.class})
    static class ContextoSeguridad {

        @Bean
        AuthService authService() {
            return mock(AuthService.class);
        }

        @Bean
        RolService rolService() {
            return mock(RolService.class);
        }

        @Bean
        UsuarioService usuarioService() {
            return mock(UsuarioService.class);
        }
    }

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthService authService;

    @Autowired
    private RolService rolService;

    @Autowired
    private UsuarioService usuarioService;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        reset(authService, rolService, usuarioService);
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    private String bearer(long id, String rol) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("ms-usuarios")
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(600))
                .subject("usuario" + id)
                .claim("uid", id)
                .claim("rol", rol)
                .build();
        return "Bearer " + jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    @DisplayName("El login es publico y no exige token")
    void loginEsPublico() throws Exception {
        when(authService.login(any()))
                .thenReturn(new LoginResponse("token", "Bearer", 120, 3L, "camila.rojas", "USUARIO"));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreUsuario\":\"camila.rojas\",\"clave\":\"Usuario2026*\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreUsuario").value("camila.rojas"));
    }

    @Test
    @DisplayName("Sin token una ruta protegida responde 401 en formato JSON")
    void sinTokenResponde401() throws Exception {
        mockMvc.perform(get("/api/usuarios/3"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/json;charset=UTF-8"))
                .andExpect(jsonPath("$.estado").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.mensaje").value("Debes iniciar sesion con un token valido"))
                .andExpect(jsonPath("$.ruta").value("/api/usuarios/3"));
    }

    @Test
    @DisplayName("Un token alterado responde 401")
    void tokenAlteradoResponde401() throws Exception {
        mockMvc.perform(get("/api/usuarios/3").header(HttpHeaders.AUTHORIZATION, bearer(3, "USUARIO") + "x"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Un USUARIO que entra a la gestion de roles recibe 403 en formato JSON")
    void usuarioSinRolAdminRecibe403() throws Exception {
        mockMvc.perform(get("/api/roles").header(HttpHeaders.AUTHORIZATION, bearer(3, "USUARIO")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.estado").value(403))
                .andExpect(jsonPath("$.mensaje").value("Tu rol no tiene permiso para esta operacion"));
    }

    @Test
    @DisplayName("Un USUARIO no puede listar todos los usuarios")
    void usuarioNoPuedeListarUsuarios() throws Exception {
        mockMvc.perform(get("/api/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(3, "USUARIO")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("El claim rol del token se convierte en ROLE_ADMIN y permite gestionar roles")
    void adminPuedeGestionarRoles() throws Exception {
        when(rolService.getAllRoles()).thenReturn(List.of());

        mockMvc.perform(get("/api/roles").header(HttpHeaders.AUTHORIZATION, bearer(1, "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Con un token valido el controlador recibe el Jwt de quien consulta")
    void tokenValidoLlegaAlControlador() throws Exception {
        when(usuarioService.getUsuarioById(eq(3L), any(Jwt.class))).thenReturn(new UsuarioResponse(3L,
                "camila.rojas", "camila.rojas@foro.cl", "Camila Rojas", true, LocalDateTime.now(), "USUARIO"));

        mockMvc.perform(get("/api/usuarios/3").header(HttpHeaders.AUTHORIZATION, bearer(3, "USUARIO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreUsuario").value("camila.rojas"));
        verify(usuarioService).getUsuarioById(eq(3L), any(Jwt.class));
    }

    @Test
    @DisplayName("CORS permite al frontend autorizado y responde la solicitud previa")
    void corsPermiteOrigenAutorizado() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200"));
    }

    @Test
    @DisplayName("CORS rechaza un origen no autorizado")
    void corsRechazaOrigenDesconocido() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://sitio-desconocido.cl")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Las claves se cifran con BCrypt")
    void clavesSeCifranConBcrypt() {
        String hash = passwordEncoder.encode("Usuario2026*");

        assertTrue(hash.startsWith("$2"));
        assertTrue(passwordEncoder.matches("Usuario2026*", hash));
    }
}
