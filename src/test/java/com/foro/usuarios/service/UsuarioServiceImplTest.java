package com.foro.usuarios.service;

import com.foro.usuarios.dto.UsuarioRequest;
import com.foro.usuarios.dto.UsuarioResponse;
import com.foro.usuarios.dto.UsuarioUpdateRequest;
import com.foro.usuarios.exception.AccesoDenegadoException;
import com.foro.usuarios.exception.ConflictoException;
import com.foro.usuarios.exception.RecursoNoEncontradoException;
import com.foro.usuarios.exception.SolicitudInvalidaException;
import com.foro.usuarios.model.Rol;
import com.foro.usuarios.model.Usuario;
import com.foro.usuarios.repository.RolRepository;
import com.foro.usuarios.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceImplTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private RolRepository rolRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UsuarioServiceImpl usuarioService;

    private static Jwt token(long id, String rol) {
        return Jwt.withTokenValue("token").header("alg", "HS256")
                .subject("usuario" + id).claim("uid", id).claim("rol", rol).build();
    }

    private static Rol rol(String nombre) {
        Rol rol = new Rol();
        rol.setNombre(nombre);
        return rol;
    }

    @Test
    void registroPublicoAsignaRolUsuarioYCifraLaClave() {
        UsuarioRequest datos = new UsuarioRequest("nuevo", "nuevo@foro.cl", "Clave2026*", "Nuevo Usuario", null);
        when(rolRepository.findByNombre("USUARIO")).thenReturn(Optional.of(rol("USUARIO")));
        when(passwordEncoder.encode("Clave2026*")).thenReturn("hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(llamada -> llamada.getArgument(0));

        UsuarioResponse creado = usuarioService.createUsuario(datos, null);

        assertEquals("USUARIO", creado.rol());
        verify(passwordEncoder).encode("Clave2026*");
    }

    @Test
    void noPermiteAsignarRolSinSerAdmin() {
        UsuarioRequest datos = new UsuarioRequest("nuevo", "nuevo@foro.cl", "Clave2026*", "Nuevo Usuario", 1L);

        assertThrows(AccesoDenegadoException.class, () -> usuarioService.createUsuario(datos, token(3, "USUARIO")));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void rechazaNombreDeUsuarioDuplicado() {
        UsuarioRequest datos = new UsuarioRequest("admin", "otro@foro.cl", "Clave2026*", "Otro", null);
        when(usuarioRepository.existsByNombreUsuario("admin")).thenReturn(true);

        assertThrows(ConflictoException.class, () -> usuarioService.createUsuario(datos, null));
    }

    @Test
    void usuarioNoPuedeVerCuentaAjena() {
        assertThrows(AccesoDenegadoException.class, () -> usuarioService.getUsuarioById(1L, token(3, "USUARIO")));
    }

    @Test
    void usuarioNoPuedeCambiarSuPropioRol() {
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("yo@foro.cl", "Yo", null, 1L, null, null);

        assertThrows(AccesoDenegadoException.class, () -> usuarioService.updateUsuario(3L, datos, token(3, "USUARIO")));
    }

    @Test
    void adminRecibeErrorSiElUsuarioNoExiste() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> usuarioService.getUsuarioById(99L, token(1, "ADMIN")));
    }

    private static Usuario usuario(long id) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setClaveHash("hash-actual");
        usuario.setRol(rol("USUARIO"));
        usuario.setActivo(true);
        return usuario;
    }

    @Test
    void cambiarLaPropiaClaveExigeLaClaveActual() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuario(3)));
        when(passwordEncoder.matches("Incorrecta1*", "hash-actual")).thenReturn(false);
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("yo@foro.cl", "Yo", "Nueva2026*", null, null, "Incorrecta1*");

        assertThrows(SolicitudInvalidaException.class, () -> usuarioService.updateUsuario(3L, datos, token(3, "USUARIO")));
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void conLaClaveActualCorrectaSeCambiaLaClave() {
        Usuario yo = usuario(3);
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(yo));
        when(passwordEncoder.matches("Actual2026*", "hash-actual")).thenReturn(true);
        when(passwordEncoder.encode("Nueva2026*")).thenReturn("hash-nuevo");
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("yo@foro.cl", "Yo", "Nueva2026*", null, null, "Actual2026*");

        usuarioService.updateUsuario(3L, datos, token(3, "USUARIO"));

        assertEquals("hash-nuevo", yo.getClaveHash());
    }

    @Test
    void unAdminCambiaLaClaveDeOtroSinClaveActual() {
        Usuario otro = usuario(3);
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(otro));
        when(passwordEncoder.encode("Nueva2026*")).thenReturn("hash-nuevo");
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("otro@foro.cl", "Otro", "Nueva2026*", null, null, null);

        usuarioService.updateUsuario(3L, datos, token(1, "ADMIN"));

        assertEquals("hash-nuevo", otro.getClaveHash());
    }

    private static Usuario usuarioCompleto(long id, String nombreUsuario, String rol) {
        Usuario usuario = usuario(id);
        usuario.setNombreUsuario(nombreUsuario);
        usuario.setCorreo(nombreUsuario + "@foro.cl");
        usuario.setNombreCompleto("Nombre " + nombreUsuario);
        usuario.setRol(rol(rol));
        return usuario;
    }

    @Test
    @DisplayName("Sin filtro de rol lista todos los usuarios ordenados por id")
    void listaTodosSinFiltro() {
        when(usuarioRepository.findAllByOrderByIdAsc())
                .thenReturn(List.of(usuarioCompleto(1, "admin", "ADMIN"), usuarioCompleto(3, "camila", "USUARIO")));

        List<UsuarioResponse> usuarios = usuarioService.getAllUsuarios(null);

        assertEquals(2, usuarios.size());
        assertEquals("admin", usuarios.get(0).nombreUsuario());
        assertEquals("USUARIO", usuarios.get(1).rol());
        verify(usuarioRepository, never()).findByRolNombreOrderByIdAsc(any());
    }

    @Test
    @DisplayName("Un filtro de rol en blanco se trata como sin filtro")
    void filtroEnBlancoListaTodos() {
        when(usuarioRepository.findAllByOrderByIdAsc()).thenReturn(List.of());

        assertEquals(0, usuarioService.getAllUsuarios("   ").size());
        verify(usuarioRepository).findAllByOrderByIdAsc();
    }

    @Test
    @DisplayName("El filtro por rol se busca en mayusculas")
    void filtraPorRolEnMayusculas() {
        when(usuarioRepository.findByRolNombreOrderByIdAsc("MODERADOR"))
                .thenReturn(List.of(usuarioCompleto(2, "moderador", "MODERADOR")));

        List<UsuarioResponse> usuarios = usuarioService.getAllUsuarios("moderador");

        assertEquals(1, usuarios.size());
        assertEquals("MODERADOR", usuarios.get(0).rol());
    }

    @Test
    @DisplayName("Un usuario puede ver su propia cuenta")
    void usuarioVeSuPropiaCuenta() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioCompleto(3, "camila", "USUARIO")));

        UsuarioResponse respuesta = usuarioService.getUsuarioById(3L, token(3, "USUARIO"));

        assertEquals(3L, respuesta.id());
        assertEquals("camila@foro.cl", respuesta.correo());
        assertEquals(true, respuesta.activo());
    }

    @Test
    @DisplayName("Un ADMIN puede ver la cuenta de otro usuario")
    void adminVeCuentaAjena() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioCompleto(3, "camila", "USUARIO")));

        assertEquals("camila", usuarioService.getUsuarioById(3L, token(1, "ADMIN")).nombreUsuario());
    }

    @Test
    @DisplayName("Un ADMIN puede crear un usuario con un rol especifico")
    void adminCreaUsuarioConRol() {
        UsuarioRequest datos = new UsuarioRequest("mod2", "mod2@foro.cl", "Clave2026*", "Moderador Dos", 2L);
        when(rolRepository.findById(2L)).thenReturn(Optional.of(rol("MODERADOR")));
        when(passwordEncoder.encode("Clave2026*")).thenReturn("hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(llamada -> llamada.getArgument(0));

        UsuarioResponse creado = usuarioService.createUsuario(datos, token(1, "ADMIN"));

        assertEquals("MODERADOR", creado.rol());
        assertEquals("mod2@foro.cl", creado.correo());
        assertEquals("Moderador Dos", creado.nombreCompleto());
        verify(rolRepository, never()).findByNombre(any());
    }

    @Test
    @DisplayName("Un ADMIN que asigna un rol inexistente recibe RecursoNoEncontradoException")
    void adminAsignaRolInexistenteAlCrear() {
        UsuarioRequest datos = new UsuarioRequest("mod2", "mod2@foro.cl", "Clave2026*", "Moderador Dos", 9L);
        when(rolRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> usuarioService.createUsuario(datos, token(1, "ADMIN")));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un registro anonimo no puede elegir rol")
    void registroAnonimoNoPuedeElegirRol() {
        UsuarioRequest datos = new UsuarioRequest("nuevo", "nuevo@foro.cl", "Clave2026*", "Nuevo", 1L);

        assertThrows(AccesoDenegadoException.class, () -> usuarioService.createUsuario(datos, null));
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Rechaza registrar un correo que ya existe")
    void rechazaCorreoDuplicadoAlCrear() {
        UsuarioRequest datos = new UsuarioRequest("nuevo", "admin@foro.cl", "Clave2026*", "Nuevo", null);
        when(usuarioRepository.existsByNombreUsuario("nuevo")).thenReturn(false);
        when(usuarioRepository.existsByCorreo("admin@foro.cl")).thenReturn(true);

        ConflictoException error = assertThrows(ConflictoException.class,
                () -> usuarioService.createUsuario(datos, null));
        assertEquals("El correo admin@foro.cl ya esta registrado", error.getMessage());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Si falta el rol USUARIO en la base se informa un error de configuracion")
    void faltaRolPorDefecto() {
        UsuarioRequest datos = new UsuarioRequest("nuevo", "nuevo@foro.cl", "Clave2026*", "Nuevo", null);
        when(rolRepository.findByNombre("USUARIO")).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, () -> usuarioService.createUsuario(datos, null));
    }

    @Test
    @DisplayName("Un ADMIN puede cambiar el rol y desactivar a otro usuario")
    void adminCambiaRolYEstado() {
        Usuario camila = usuarioCompleto(3, "camila", "USUARIO");
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(camila));
        when(rolRepository.findById(2L)).thenReturn(Optional.of(rol("MODERADOR")));
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("camila@foro.cl", "Camila Rojas", null, 2L, false, null);

        UsuarioResponse respuesta = usuarioService.updateUsuario(3L, datos, token(1, "ADMIN"));

        assertEquals("MODERADOR", respuesta.rol());
        assertFalse(respuesta.activo());
        assertEquals("Camila Rojas", respuesta.nombreCompleto());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    @DisplayName("Un ADMIN puede reactivar una cuenta sin cambiar su rol")
    void adminReactivaCuenta() {
        Usuario camila = usuarioCompleto(3, "camila", "USUARIO");
        camila.setActivo(false);
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(camila));
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("camila@foro.cl", "Camila", null, null, true, null);

        UsuarioResponse respuesta = usuarioService.updateUsuario(3L, datos, token(1, "ADMIN"));

        assertEquals(true, respuesta.activo());
        assertEquals("USUARIO", respuesta.rol());
        verify(rolRepository, never()).findById(any());
    }

    @Test
    @DisplayName("Un usuario no puede desactivar su propia cuenta")
    void usuarioNoPuedeCambiarSuEstado() {
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("yo@foro.cl", "Yo", null, null, false, null);

        assertThrows(AccesoDenegadoException.class, () -> usuarioService.updateUsuario(3L, datos, token(3, "USUARIO")));
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Un usuario no puede editar una cuenta ajena")
    void usuarioNoPuedeEditarCuentaAjena() {
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("otro@foro.cl", "Otro", null, null, null, null);

        assertThrows(AccesoDenegadoException.class, () -> usuarioService.updateUsuario(4L, datos, token(3, "USUARIO")));
    }

    @Test
    @DisplayName("Actualizar con un correo de otro usuario lanza conflicto")
    void actualizarConCorreoDeOtroLanzaConflicto() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioCompleto(3, "camila", "USUARIO")));
        when(usuarioRepository.existsByCorreoAndIdNot("admin@foro.cl", 3L)).thenReturn(true);
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("admin@foro.cl", "Camila", null, null, null, null);

        assertThrows(ConflictoException.class, () -> usuarioService.updateUsuario(3L, datos, token(3, "USUARIO")));
    }

    @Test
    @DisplayName("Actualizar un usuario inexistente lanza RecursoNoEncontradoException")
    void actualizarUsuarioInexistente() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("x@foro.cl", "X", null, null, null, null);

        assertThrows(RecursoNoEncontradoException.class,
                () -> usuarioService.updateUsuario(99L, datos, token(1, "ADMIN")));
    }

    @Test
    @DisplayName("Asignar un rol inexistente al actualizar lanza RecursoNoEncontradoException")
    void actualizarConRolInexistente() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioCompleto(3, "camila", "USUARIO")));
        when(rolRepository.findById(9L)).thenReturn(Optional.empty());
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("camila@foro.cl", "Camila", null, 9L, null, null);

        assertThrows(RecursoNoEncontradoException.class,
                () -> usuarioService.updateUsuario(3L, datos, token(1, "ADMIN")));
    }

    @Test
    @DisplayName("Una clave en blanco no reemplaza la clave actual")
    void claveEnBlancoNoSeCambia() {
        Usuario yo = usuarioCompleto(3, "camila", "USUARIO");
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(yo));
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("nuevo@foro.cl", "Camila R", "   ", null, null, null);

        UsuarioResponse respuesta = usuarioService.updateUsuario(3L, datos, token(3, "USUARIO"));

        assertEquals("hash-actual", yo.getClaveHash());
        assertEquals("nuevo@foro.cl", respuesta.correo());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    @DisplayName("Cambiar la propia clave sin enviar la clave actual es rechazado")
    void cambiarPropiaClaveSinClaveActual() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuario(3)));
        UsuarioUpdateRequest datos = new UsuarioUpdateRequest("yo@foro.cl", "Yo", "Nueva2026*", null, null, null);

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> usuarioService.updateUsuario(3L, datos, token(3, "USUARIO")));
        assertEquals("La clave actual no es correcta", error.getMessage());
        verify(passwordEncoder, never()).matches(any(), any());
    }

    @Test
    @DisplayName("Un usuario puede eliminar su propia cuenta")
    void usuarioEliminaSuPropiaCuenta() {
        Usuario yo = usuarioCompleto(3, "camila", "USUARIO");
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(yo));

        usuarioService.deleteUsuario(3L, token(3, "USUARIO"));

        verify(usuarioRepository).delete(yo);
    }

    @Test
    @DisplayName("Un ADMIN puede eliminar la cuenta de otro usuario")
    void adminEliminaCuentaAjena() {
        Usuario camila = usuarioCompleto(3, "camila", "USUARIO");
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(camila));

        usuarioService.deleteUsuario(3L, token(1, "ADMIN"));

        verify(usuarioRepository).delete(camila);
    }

    @Test
    @DisplayName("Un usuario no puede eliminar una cuenta ajena")
    void usuarioNoEliminaCuentaAjena() {
        assertThrows(AccesoDenegadoException.class, () -> usuarioService.deleteUsuario(1L, token(3, "USUARIO")));
        verify(usuarioRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Eliminar un usuario inexistente lanza RecursoNoEncontradoException")
    void eliminarUsuarioInexistente() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> usuarioService.deleteUsuario(99L, token(1, "ADMIN")));
        verify(usuarioRepository, never()).delete(any());
    }
}
