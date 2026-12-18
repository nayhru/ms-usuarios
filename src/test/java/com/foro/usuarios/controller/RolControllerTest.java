package com.foro.usuarios.controller;

import com.foro.usuarios.dto.RolRequest;
import com.foro.usuarios.exception.ConflictoException;
import com.foro.usuarios.exception.GlobalExceptionHandler;
import com.foro.usuarios.exception.RecursoNoEncontradoException;
import com.foro.usuarios.model.Rol;
import com.foro.usuarios.service.RolService;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RolControllerTest {

    @Mock
    private RolService rolService;

    @InjectMocks
    private RolController rolController;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(rolController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static Rol rol(long id, String nombre) {
        Rol rol = new Rol();
        rol.setId(id);
        rol.setNombre(nombre);
        rol.setDescripcion("Rol " + nombre);
        return rol;
    }

    @Test
    @DisplayName("GET /api/roles responde 200 con la lista de roles")
    void listarRolesResponde200() throws Exception {
        when(rolService.getAllRoles()).thenReturn(List.of(rol(1, "ADMIN"), rol(2, "MODERADOR")));

        mockMvc.perform(get("/api/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].nombre").value("ADMIN"))
                .andExpect(jsonPath("$[1].descripcion").value("Rol MODERADOR"));
    }

    @Test
    @DisplayName("GET /api/roles/{id} responde 200 con el rol")
    void obtenerRolResponde200() throws Exception {
        when(rolService.getRolById(1L)).thenReturn(rol(1, "ADMIN"));

        mockMvc.perform(get("/api/roles/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nombre").value("ADMIN"));
    }

    @Test
    @DisplayName("GET /api/roles/{id} de un rol inexistente responde 404")
    void obtenerRolInexistenteResponde404() throws Exception {
        when(rolService.getRolById(99L)).thenThrow(new RecursoNoEncontradoException("No existe el rol con id 99"));

        mockMvc.perform(get("/api/roles/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("No existe el rol con id 99"))
                .andExpect(jsonPath("$.ruta").value("/api/roles/99"));
    }

    @Test
    @DisplayName("GET /api/roles/{id} con un id que no es numero responde 400")
    void obtenerRolConIdNoNumericoResponde400() throws Exception {
        mockMvc.perform(get("/api/roles/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El valor 'abc' no es valido para el parametro id"));
        verifyNoInteractions(rolService);
    }

    @Test
    @DisplayName("POST /api/roles con datos validos responde 201 con el rol creado")
    void crearRolResponde201() throws Exception {
        when(rolService.createRol(new RolRequest("EDITOR", "Edita contenido"))).thenReturn(rol(4, "EDITOR"));

        mockMvc.perform(post("/api/roles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"EDITOR\",\"descripcion\":\"Edita contenido\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.nombre").value("EDITOR"));
    }

    @Test
    @DisplayName("POST /api/roles con un nombre en minusculas responde 400")
    void crearRolConNombreInvalidoResponde400() throws Exception {
        mockMvc.perform(post("/api/roles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"editor\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.nombre").value("El nombre debe tener entre 3 y 30 letras mayusculas"));
        verifyNoInteractions(rolService);
    }

    @Test
    @DisplayName("POST /api/roles con un nombre repetido responde 409")
    void crearRolDuplicadoResponde409() throws Exception {
        when(rolService.createRol(any())).thenThrow(new ConflictoException("Ya existe el rol ADMIN"));

        mockMvc.perform(post("/api/roles").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"ADMIN\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.estado").value(409))
                .andExpect(jsonPath("$.mensaje").value("Ya existe el rol ADMIN"));
    }

    @Test
    @DisplayName("PUT /api/roles/{id} responde 200 con el rol actualizado")
    void actualizarRolResponde200() throws Exception {
        when(rolService.updateRol(2L, new RolRequest("MODERADOR_JEFE", null))).thenReturn(rol(2, "MODERADOR_JEFE"));

        mockMvc.perform(put("/api/roles/2").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"MODERADOR_JEFE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("MODERADOR_JEFE"));
    }

    @Test
    @DisplayName("DELETE /api/roles/{id} responde 204 sin contenido")
    void eliminarRolResponde204() throws Exception {
        mockMvc.perform(delete("/api/roles/4"))
                .andExpect(status().isNoContent());
        verify(rolService).deleteRol(4L);
    }

    @Test
    @DisplayName("DELETE /api/roles/{id} de un rol con usuarios responde 409")
    void eliminarRolConUsuariosResponde409() throws Exception {
        doThrow(new ConflictoException("No se puede eliminar el rol USUARIO porque tiene usuarios asignados"))
                .when(rolService).deleteRol(3L);

        mockMvc.perform(delete("/api/roles/3"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje")
                        .value("No se puede eliminar el rol USUARIO porque tiene usuarios asignados"));
    }

    @Test
    @DisplayName("Un metodo HTTP no soportado responde 405")
    void metodoNoSoportadoResponde405() throws Exception {
        mockMvc.perform(patch("/api/roles/1"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.mensaje").value("El metodo PATCH no esta permitido en esta ruta"));
    }
}
