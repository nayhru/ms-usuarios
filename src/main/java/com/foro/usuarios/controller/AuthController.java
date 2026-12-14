package com.foro.usuarios.controller;

import com.foro.usuarios.dto.LoginRequest;
import com.foro.usuarios.dto.LoginResponse;
import com.foro.usuarios.dto.MensajeResponse;
import com.foro.usuarios.dto.RecuperarRequest;
import com.foro.usuarios.dto.RecuperarResponse;
import com.foro.usuarios.dto.RestablecerRequest;
import com.foro.usuarios.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest credenciales) {
        return authService.login(credenciales);
    }

    // Paso 1 de "Olvide mi clave": genera un codigo de 6 digitos (el envio por correo es simulado)
    @PostMapping("/recuperar")
    public RecuperarResponse recuperar(@Valid @RequestBody RecuperarRequest solicitud) {
        return authService.recuperar(solicitud);
    }

    // Paso 2: con el codigo vigente se define la nueva clave
    @PostMapping("/restablecer")
    public MensajeResponse restablecer(@Valid @RequestBody RestablecerRequest solicitud) {
        return authService.restablecer(solicitud);
    }
}
