package com.foro.usuarios.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntidadesTest {

    @Test
    @DisplayName("Al guardar un usuario nuevo se registra la fecha y queda activo por defecto")
    void usuarioNuevoQuedaActivoConFecha() {
        Usuario usuario = new Usuario();

        usuario.alCrear();

        assertNotNull(usuario.getFechaRegistro());
        assertTrue(usuario.getActivo());
    }

    @Test
    @DisplayName("Al guardar un usuario creado como inactivo se respeta su estado")
    void usuarioInactivoConservaSuEstado() {
        Usuario usuario = new Usuario();
        usuario.setActivo(false);

        usuario.alCrear();

        assertNotNull(usuario.getFechaRegistro());
        assertFalse(usuario.getActivo());
    }

    @Test
    @DisplayName("Al guardar un codigo de recuperacion se registra su fecha de creacion")
    void codigoRegistraFechaDeCreacion() {
        CodigoRecuperacion codigo = new CodigoRecuperacion();

        codigo.alCrear();

        assertNotNull(codigo.getFechaCreacion());
    }

    private static CodigoRecuperacion codigo(LocalDateTime expira, boolean usado) {
        CodigoRecuperacion codigo = new CodigoRecuperacion();
        codigo.setFechaExpiracion(expira);
        codigo.setUsado(usado);
        return codigo;
    }

    @Test
    @DisplayName("Un codigo sin usar y antes de su expiracion esta vigente")
    void codigoSinUsarYNoVencidoEstaVigente() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 1, 12, 0);

        assertTrue(codigo(ahora.plusMinutes(1), false).estaVigente(ahora));
    }

    @Test
    @DisplayName("Un codigo vencido no esta vigente")
    void codigoVencidoNoEstaVigente() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 1, 12, 0);

        assertFalse(codigo(ahora.minusSeconds(1), false).estaVigente(ahora));
        assertFalse(codigo(ahora, false).estaVigente(ahora));
    }

    @Test
    @DisplayName("Un codigo ya usado no esta vigente aunque no haya vencido")
    void codigoUsadoNoEstaVigente() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 1, 12, 0);

        assertFalse(codigo(ahora.plusMinutes(10), true).estaVigente(ahora));
    }
}
