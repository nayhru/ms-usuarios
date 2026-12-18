package com.foro.usuarios.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;

import javax.crypto.SecretKey;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtConfigTest {

    // Clave ficticia solo para pruebas: HS256 exige al menos 32 bytes
    private static final String SECRETO_PRUEBA = "clave-de-prueba-unitaria-de-32-bytes-o-mas";

    private final JwtConfig config = new JwtConfig();

    private static String firmar(JwtEncoder encoder, Instant expira) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("ms-usuarios")
                .issuedAt(expira.minusSeconds(3600))
                .expiresAt(expira)
                .subject("camila.rojas")
                .claim("uid", 3L)
                .claim("rol", "USUARIO")
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    @DisplayName("La clave JWT se construye con el algoritmo HmacSHA256")
    void claveUsaHmacSha256() {
        SecretKey clave = config.claveJwt(SECRETO_PRUEBA);

        assertEquals("HmacSHA256", clave.getAlgorithm());
    }

    @Test
    @DisplayName("Un token firmado con el encoder se valida con el decoder y conserva sus claims")
    void tokenFirmadoSeValida() {
        SecretKey clave = config.claveJwt(SECRETO_PRUEBA);
        String token = firmar(config.jwtEncoder(clave), Instant.now().plusSeconds(600));

        Jwt decodificado = config.jwtDecoder(clave).decode(token);

        assertEquals("camila.rojas", decodificado.getSubject());
        assertEquals("USUARIO", decodificado.getClaimAsString("rol"));
        assertEquals(3L, ((Number) decodificado.getClaim("uid")).longValue());
    }

    @Test
    @DisplayName("Un token firmado con otra clave es rechazado")
    void tokenConOtraClaveEsRechazado() {
        SecretKey otraClave = config.claveJwt("otra-clave-de-prueba-unitaria-de-32-bytes");
        String token = firmar(config.jwtEncoder(otraClave), Instant.now().plusSeconds(600));
        JwtDecoder decoder = config.jwtDecoder(config.claveJwt(SECRETO_PRUEBA));

        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    @Test
    @DisplayName("Un token vencido es rechazado")
    void tokenVencidoEsRechazado() {
        SecretKey clave = config.claveJwt(SECRETO_PRUEBA);
        String token = firmar(config.jwtEncoder(clave), Instant.now().minusSeconds(600));
        JwtDecoder decoder = config.jwtDecoder(clave);

        assertThrows(JwtException.class, () -> decoder.decode(token));
    }
}
