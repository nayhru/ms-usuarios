package com.foro.usuarios.service;

import com.foro.usuarios.dto.RolRequest;
import com.foro.usuarios.exception.ConflictoException;
import com.foro.usuarios.exception.RecursoNoEncontradoException;
import com.foro.usuarios.model.Rol;
import com.foro.usuarios.repository.RolRepository;
import com.foro.usuarios.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RolServiceImplTest {

    @Mock
    private RolRepository rolRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private RolServiceImpl rolService;

    private static Rol rol(long id, String nombre) {
        Rol rol = new Rol();
        rol.setId(id);
        rol.setNombre(nombre);
        rol.setDescripcion("Rol " + nombre);
        return rol;
    }

    @Test
    @DisplayName("Lista todos los roles registrados")
    void listaTodosLosRoles() {
        when(rolRepository.findAll()).thenReturn(List.of(rol(1, "ADMIN"), rol(2, "USUARIO")));

        List<Rol> roles = rolService.getAllRoles();

        assertEquals(2, roles.size());
        assertEquals("ADMIN", roles.get(0).getNombre());
    }

    @Test
    @DisplayName("Obtiene un rol existente por su id")
    void obtieneRolPorId() {
        Rol admin = rol(1, "ADMIN");
        when(rolRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertSame(admin, rolService.getRolById(1L));
    }

    @Test
    @DisplayName("Buscar un rol inexistente lanza RecursoNoEncontradoException")
    void rolInexistenteLanzaNoEncontrado() {
        when(rolRepository.findById(99L)).thenReturn(Optional.empty());

        RecursoNoEncontradoException error = assertThrows(RecursoNoEncontradoException.class,
                () -> rolService.getRolById(99L));
        assertEquals("No existe el rol con id 99", error.getMessage());
    }

    @Test
    @DisplayName("Crea un rol nuevo con nombre y descripcion")
    void creaRolNuevo() {
        when(rolRepository.existsByNombre("EDITOR")).thenReturn(false);
        when(rolRepository.save(any(Rol.class))).thenAnswer(llamada -> {
            Rol guardado = llamada.getArgument(0);
            guardado.setId(4L);
            return guardado;
        });

        Rol creado = rolService.createRol(new RolRequest("EDITOR", "Edita contenido"));

        assertEquals(4L, creado.getId());
        assertEquals("EDITOR", creado.getNombre());
        assertEquals("Edita contenido", creado.getDescripcion());
    }

    @Test
    @DisplayName("No permite crear un rol con un nombre que ya existe")
    void noCreaRolDuplicado() {
        when(rolRepository.existsByNombre("ADMIN")).thenReturn(true);

        assertThrows(ConflictoException.class, () -> rolService.createRol(new RolRequest("ADMIN", "Duplicado")));
        verify(rolRepository, never()).save(any());
    }

    @Test
    @DisplayName("Actualiza el nombre y la descripcion de un rol existente")
    void actualizaRol() {
        Rol moderador = rol(2, "MODERADOR");
        when(rolRepository.findById(2L)).thenReturn(Optional.of(moderador));
        when(rolRepository.existsByNombreAndIdNot("MODERADOR_JEFE", 2L)).thenReturn(false);

        Rol actualizado = rolService.updateRol(2L, new RolRequest("MODERADOR_JEFE", "Modera y supervisa"));

        assertEquals("MODERADOR_JEFE", actualizado.getNombre());
        assertEquals("Modera y supervisa", actualizado.getDescripcion());
    }

    @Test
    @DisplayName("Actualizar un rol con el nombre de otro rol lanza conflicto")
    void actualizarRolConNombreDeOtroLanzaConflicto() {
        Rol moderador = rol(2, "MODERADOR");
        when(rolRepository.findById(2L)).thenReturn(Optional.of(moderador));
        when(rolRepository.existsByNombreAndIdNot("ADMIN", 2L)).thenReturn(true);

        assertThrows(ConflictoException.class, () -> rolService.updateRol(2L, new RolRequest("ADMIN", null)));
        assertEquals("MODERADOR", moderador.getNombre());
    }

    @Test
    @DisplayName("Actualizar un rol inexistente lanza RecursoNoEncontradoException")
    void actualizarRolInexistente() {
        when(rolRepository.findById(50L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> rolService.updateRol(50L, new RolRequest("EDITOR", null)));
    }

    @Test
    @DisplayName("Elimina un rol que no tiene usuarios asignados")
    void eliminaRolSinUsuarios() {
        Rol editor = rol(4, "EDITOR");
        when(rolRepository.findById(4L)).thenReturn(Optional.of(editor));
        when(usuarioRepository.existsByRolId(4L)).thenReturn(false);

        rolService.deleteRol(4L);

        verify(rolRepository).delete(editor);
    }

    @Test
    @DisplayName("No elimina un rol que tiene usuarios asignados")
    void noEliminaRolConUsuarios() {
        Rol usuario = rol(3, "USUARIO");
        when(rolRepository.findById(3L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.existsByRolId(3L)).thenReturn(true);

        ConflictoException error = assertThrows(ConflictoException.class, () -> rolService.deleteRol(3L));
        assertEquals("No se puede eliminar el rol USUARIO porque tiene usuarios asignados", error.getMessage());
        verify(rolRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Eliminar un rol inexistente lanza RecursoNoEncontradoException")
    void eliminarRolInexistente() {
        when(rolRepository.findById(77L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> rolService.deleteRol(77L));
        verify(rolRepository, never()).delete(any());
    }
}
