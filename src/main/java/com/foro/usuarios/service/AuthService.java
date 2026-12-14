package com.foro.usuarios.service;

import com.foro.usuarios.dto.LoginRequest;
import com.foro.usuarios.dto.LoginResponse;
import com.foro.usuarios.dto.MensajeResponse;
import com.foro.usuarios.dto.RecuperarRequest;
import com.foro.usuarios.dto.RecuperarResponse;
import com.foro.usuarios.dto.RestablecerRequest;

public interface AuthService {

    LoginResponse login(LoginRequest credenciales);

    RecuperarResponse recuperar(RecuperarRequest solicitud);

    MensajeResponse restablecer(RestablecerRequest solicitud);
}
