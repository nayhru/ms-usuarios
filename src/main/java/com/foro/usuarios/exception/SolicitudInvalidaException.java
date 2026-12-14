package com.foro.usuarios.exception;

// Datos con formato correcto pero que no cumplen una regla del negocio (por ejemplo un codigo vencido)
public class SolicitudInvalidaException extends RuntimeException {

    public SolicitudInvalidaException(String mensaje) {
        super(mensaje);
    }
}
