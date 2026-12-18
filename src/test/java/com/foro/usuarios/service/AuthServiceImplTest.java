package com.foro.usuarios.service;

import com.foro.usuarios.dto.LoginRequest;
import com.foro.usuarios.dto.LoginResponse;
import com.foro.usuarios.dto.MensajeResponse;
import com.foro.usuarios.dto.RecuperarRequest;
import com.foro.usuarios.dto.RecuperarResponse;
import com.foro.usuarios.dto.RestablecerRequest;
import com.foro.usuarios.exception.CredencialesInvalidasException;
import com.foro.usuarios.exception.RecursoNoEncontradoException;
import com.foro.usuarios.exception.SolicitudInvalidaException;
import com.foro.usuarios.model.CodigoRecuperacion;
import com.foro.usuarios.model.Rol;
import com.foro.usuarios.model.Usuario;
import com.foro.usuarios.repository.CodigoRecuperacionRepository;
import com.foro.usuarios.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private CodigoRecuperacionRepository codigoRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtEncoder jwtEncoder;

    @InjectMocks
    private AuthServiceImpl authService;

    @BeforeEach
    void configurarExpiracion() {
        ReflectionTestUtils.setField(authService, "expiracionMinutos", 120L);
    }

    private static Usuario camila() {
        Rol rol = new Rol();
        rol.setNombre("USUARIO");
        Usuario usuario = new Usuario();
        usuario.setId(3L);
        usuario.setNombreUsuario("camila.rojas");
        usuario.setCorreo("camila.rojas@foro.cl");
        usuario.setClaveHash("hash");
        usuario.setActivo(true);
        usuario.setRol(rol);
        return usuario;
    }

    private static CodigoRecuperacion codigo(String valor, LocalDateTime expira, boolean usado) {
        CodigoRecuperacion codigo = new CodigoRecuperacion();
        codigo.setUsuario(camila());
        codigo.setCodigo(valor);
        codigo.setFechaExpiracion(expira);
        codigo.setUsado(usado);
        return codigo;
    }

    @Test
    void elLoginBuscaPorCorreoSiNoEncuentraElNombre() {
        when(usuarioRepository.findByNombreUsuario("camila.rojas@foro.cl")).thenReturn(Optional.empty());
        when(usuarioRepository.findByCorreoIgnoreCase("camila.rojas@foro.cl")).thenReturn(Optional.of(camila()));
        when(passwordEncoder.matches("Mala1234*", "hash")).thenReturn(false);

        assertThrows(CredencialesInvalidasException.class,
                () -> authService.login(new LoginRequest("camila.rojas@foro.cl", "Mala1234*")));
        verify(usuarioRepository).findByCorreoIgnoreCase("camila.rojas@foro.cl");
    }

    @Test
    void recuperarGeneraUnCodigoDeSeisDigitosYAnulaLosAnteriores() {
        CodigoRecuperacion anterior = codigo("111111", LocalDateTime.now().plusMinutes(5), false);
        when(usuarioRepository.findByCorreoIgnoreCase("camila.rojas@foro.cl")).thenReturn(Optional.of(camila()));
        when(codigoRepository.findByUsuarioIdAndUsadoFalse(3L)).thenReturn(List.of(anterior));

        RecuperarResponse respuesta = authService.recuperar(new RecuperarRequest("camila.rojas@foro.cl"));

        assertTrue(respuesta.codigo().matches("\\d{6}"));
        assertEquals(15, respuesta.expiraEnMinutos());
        assertTrue(anterior.isUsado());
        verify(codigoRepository).save(any(CodigoRecuperacion.class));
    }

    @Test
    void recuperarConCorreoDesconocidoResponde404() {
        when(usuarioRepository.findByCorreoIgnoreCase("nadie@foro.cl")).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> authService.recuperar(new RecuperarRequest("nadie@foro.cl")));
    }

    @Test
    void restablecerConCodigoVigenteCambiaLaClaveYLoMarcaUsado() {
        Usuario usuario = camila();
        CodigoRecuperacion vigente = codigo("123456", LocalDateTime.now().plusMinutes(10), false);
        when(usuarioRepository.findByCorreoIgnoreCase("camila.rojas@foro.cl")).thenReturn(Optional.of(usuario));
        when(codigoRepository.findFirstByUsuarioIdAndCodigoAndUsadoFalseOrderByFechaCreacionDesc(3L, "123456"))
                .thenReturn(Optional.of(vigente));
        when(passwordEncoder.encode("Nueva2026*")).thenReturn("hash-nuevo");

        authService.restablecer(new RestablecerRequest("camila.rojas@foro.cl", "123456", "Nueva2026*"));

        assertEquals("hash-nuevo", usuario.getClaveHash());
        assertTrue(vigente.isUsado());
    }

    @Test
    void restablecerConCodigoVencidoEsRechazado() {
        when(usuarioRepository.findByCorreoIgnoreCase("camila.rojas@foro.cl")).thenReturn(Optional.of(camila()));
        when(codigoRepository.findFirstByUsuarioIdAndCodigoAndUsadoFalseOrderByFechaCreacionDesc(3L, "123456"))
                .thenReturn(Optional.of(codigo("123456", LocalDateTime.now().minusMinutes(1), false)));

        assertThrows(SolicitudInvalidaException.class, () -> authService.restablecer(
                new RestablecerRequest("camila.rojas@foro.cl", "123456", "Nueva2026*")));
        verify(passwordEncoder, never()).encode(any());
    }

    private static Jwt tokenFirmado() {
        return new Jwt("valor-del-token", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("alg", "HS256"), Map.of("sub", "camila.rojas"));
    }

    @Test
    @DisplayName("Login correcto con nombre de usuario entrega token Bearer con el rol")
    void loginCorrectoEntregaTokenBearer() {
        when(usuarioRepository.findByNombreUsuario("camila.rojas")).thenReturn(Optional.of(camila()));
        when(passwordEncoder.matches("Usuario2026*", "hash")).thenReturn(true);
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(tokenFirmado());

        LoginResponse respuesta = authService.login(new LoginRequest("  camila.rojas  ", "Usuario2026*"));

        assertEquals("valor-del-token", respuesta.token());
        assertEquals("Bearer", respuesta.tipo());
        assertEquals(120, respuesta.expiraEnMinutos());
        assertEquals(3L, respuesta.usuarioId());
        assertEquals("camila.rojas", respuesta.nombreUsuario());
        assertEquals("USUARIO", respuesta.rol());
        verify(usuarioRepository, never()).findByCorreoIgnoreCase(any());
    }

    @Test
    @DisplayName("El token generado incluye el id, el rol, el emisor y la expiracion configurada")
    void elTokenIncluyeLosClaimsEsperados() {
        when(usuarioRepository.findByNombreUsuario("camila.rojas")).thenReturn(Optional.of(camila()));
        when(passwordEncoder.matches("Usuario2026*", "hash")).thenReturn(true);
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(tokenFirmado());

        authService.login(new LoginRequest("camila.rojas", "Usuario2026*"));

        ArgumentCaptor<JwtEncoderParameters> parametros = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(jwtEncoder).encode(parametros.capture());
        var claims = parametros.getValue().getClaims();
        assertEquals("camila.rojas", claims.getSubject());
        assertEquals(3L, (Long) claims.getClaim("uid"));
        assertEquals("USUARIO", claims.getClaim("rol"));
        assertEquals("ms-usuarios", claims.getClaim("iss"));
        assertEquals(120 * 60, claims.getExpiresAt().getEpochSecond() - claims.getIssuedAt().getEpochSecond());
        assertEquals("HS256", parametros.getValue().getJwsHeader().getAlgorithm().getName());
    }

    @Test
    @DisplayName("Login con correo y clave correcta tambien entrega token")
    void loginConCorreoEntregaToken() {
        when(usuarioRepository.findByNombreUsuario("camila.rojas@foro.cl")).thenReturn(Optional.empty());
        when(usuarioRepository.findByCorreoIgnoreCase("camila.rojas@foro.cl")).thenReturn(Optional.of(camila()));
        when(passwordEncoder.matches("Usuario2026*", "hash")).thenReturn(true);
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(tokenFirmado());

        LoginResponse respuesta = authService.login(new LoginRequest("camila.rojas@foro.cl", "Usuario2026*"));

        assertEquals("camila.rojas", respuesta.nombreUsuario());
    }

    @Test
    @DisplayName("Login con usuario inexistente responde credenciales invalidas sin revisar la clave")
    void loginConUsuarioInexistente() {
        when(usuarioRepository.findByNombreUsuario("fantasma")).thenReturn(Optional.empty());
        when(usuarioRepository.findByCorreoIgnoreCase("fantasma")).thenReturn(Optional.empty());

        CredencialesInvalidasException error = assertThrows(CredencialesInvalidasException.class,
                () -> authService.login(new LoginRequest("fantasma", "Clave2026*")));
        assertEquals("Usuario o clave incorrectos", error.getMessage());
        verify(passwordEncoder, never()).matches(any(), any());
        verifyNoInteractions(jwtEncoder);
    }

    @Test
    @DisplayName("Login de una cuenta desactivada es rechazado aunque la clave sea correcta")
    void loginDeCuentaDesactivadaEsRechazado() {
        Usuario inactiva = camila();
        inactiva.setActivo(false);
        when(usuarioRepository.findByNombreUsuario("camila.rojas")).thenReturn(Optional.of(inactiva));
        when(passwordEncoder.matches("Usuario2026*", "hash")).thenReturn(true);

        CredencialesInvalidasException error = assertThrows(CredencialesInvalidasException.class,
                () -> authService.login(new LoginRequest("camila.rojas", "Usuario2026*")));
        assertEquals("La cuenta esta desactivada", error.getMessage());
        verifyNoInteractions(jwtEncoder);
    }

    @Test
    @DisplayName("Recuperar sin codigos previos guarda un codigo vigente por 15 minutos")
    void recuperarSinCodigosPreviosGuardaCodigoVigente() {
        when(usuarioRepository.findByCorreoIgnoreCase("camila.rojas@foro.cl")).thenReturn(Optional.of(camila()));
        when(codigoRepository.findByUsuarioIdAndUsadoFalse(3L)).thenReturn(List.of());

        RecuperarResponse respuesta = authService.recuperar(new RecuperarRequest(" camila.rojas@foro.cl "));

        ArgumentCaptor<CodigoRecuperacion> guardado = ArgumentCaptor.forClass(CodigoRecuperacion.class);
        verify(codigoRepository).save(guardado.capture());
        CodigoRecuperacion codigo = guardado.getValue();
        assertEquals(respuesta.codigo(), codigo.getCodigo());
        assertFalse(codigo.isUsado());
        assertEquals(3L, codigo.getUsuario().getId());
        assertTrue(codigo.getFechaExpiracion().isAfter(LocalDateTime.now().plusMinutes(14)));
        assertTrue(respuesta.mensaje().contains("camila.rojas@foro.cl"));
    }

    @Test
    @DisplayName("Restablecer con correo desconocido lanza RecursoNoEncontradoException")
    void restablecerConCorreoDesconocido() {
        when(usuarioRepository.findByCorreoIgnoreCase("nadie@foro.cl")).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> authService.restablecer(
                new RestablecerRequest("nadie@foro.cl", "123456", "Nueva2026*")));
        verifyNoInteractions(codigoRepository);
    }

    @Test
    @DisplayName("Restablecer con un codigo incorrecto es rechazado")
    void restablecerConCodigoIncorrecto() {
        Usuario usuario = camila();
        when(usuarioRepository.findByCorreoIgnoreCase("camila.rojas@foro.cl")).thenReturn(Optional.of(usuario));
        when(codigoRepository.findFirstByUsuarioIdAndCodigoAndUsadoFalseOrderByFechaCreacionDesc(3L, "999999"))
                .thenReturn(Optional.empty());

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class, () -> authService.restablecer(
                new RestablecerRequest("camila.rojas@foro.cl", "999999", "Nueva2026*")));
        assertEquals("El codigo no es valido o ya vencio. Pide uno nuevo", error.getMessage());
        assertEquals("hash", usuario.getClaveHash());
    }

    @Test
    @DisplayName("Restablecer con un codigo ya usado es rechazado")
    void restablecerConCodigoYaUsado() {
        when(usuarioRepository.findByCorreoIgnoreCase("camila.rojas@foro.cl")).thenReturn(Optional.of(camila()));
        when(codigoRepository.findFirstByUsuarioIdAndCodigoAndUsadoFalseOrderByFechaCreacionDesc(3L, "123456"))
                .thenReturn(Optional.of(codigo("123456", LocalDateTime.now().plusMinutes(10), true)));

        assertThrows(SolicitudInvalidaException.class, () -> authService.restablecer(
                new RestablecerRequest("camila.rojas@foro.cl", "123456", "Nueva2026*")));
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    @DisplayName("Restablecer correctamente devuelve el mensaje de confirmacion")
    void restablecerDevuelveMensajeDeConfirmacion() {
        when(usuarioRepository.findByCorreoIgnoreCase("camila.rojas@foro.cl")).thenReturn(Optional.of(camila()));
        when(codigoRepository.findFirstByUsuarioIdAndCodigoAndUsadoFalseOrderByFechaCreacionDesc(3L, "654321"))
                .thenReturn(Optional.of(codigo("654321", LocalDateTime.now().plusMinutes(3), false)));
        when(passwordEncoder.encode("Nueva2026*")).thenReturn("hash-nuevo");

        MensajeResponse respuesta = authService.restablecer(
                new RestablecerRequest("camila.rojas@foro.cl", "654321", "Nueva2026*"));

        assertEquals("Tu clave fue actualizada. Ya puedes iniciar sesion", respuesta.mensaje());
    }
}
