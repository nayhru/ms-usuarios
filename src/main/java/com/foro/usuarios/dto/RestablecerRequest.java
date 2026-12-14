package com.foro.usuarios.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RestablecerRequest(
        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato valido")
        String correo,

        @NotBlank(message = "El codigo es obligatorio")
        @Pattern(regexp = "^\\d{6}$", message = "El codigo debe tener 6 digitos")
        String codigo,

        @NotBlank(message = "La nueva clave es obligatoria")
        @Size(min = 8, max = 60, message = "La clave debe tener entre 8 y 60 caracteres")
        String nuevaClave) {
}
