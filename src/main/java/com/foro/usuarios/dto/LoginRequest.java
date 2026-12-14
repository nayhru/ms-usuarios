package com.foro.usuarios.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        // Acepta el nombre de usuario o el correo registrado
        @NotBlank(message = "El nombre de usuario o correo es obligatorio")
        String nombreUsuario,

        @NotBlank(message = "La clave es obligatoria")
        String clave) {
}
