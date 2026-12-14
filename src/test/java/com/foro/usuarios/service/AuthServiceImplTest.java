package com.foro.usuarios.service;

import com.foro.usuarios.dto.LoginRequest;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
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

    @InjectMocks
    private AuthServiceImpl authService;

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
}
