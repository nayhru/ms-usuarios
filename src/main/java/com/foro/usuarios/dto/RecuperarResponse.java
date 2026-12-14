package com.foro.usuarios.dto;

// El codigo se devuelve en la respuesta porque el envio de correo es simulado
public record RecuperarResponse(String mensaje, String codigo, long expiraEnMinutos) {
}
