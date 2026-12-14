package com.foro.usuarios.service;

import com.foro.usuarios.dto.LoginRequest;
import com.foro.usuarios.dto.LoginResponse;
import com.foro.usuarios.dto.MensajeResponse;
import com.foro.usuarios.dto.RecuperarRequest;
import com.foro.usuarios.dto.RecuperarResponse;
import com.foro.usuarios.dto.RestablecerRequest;
import com.foro.usuarios.exception.CredencialesInvalidasException;
import com.foro.usuarios.exception.RecursoNoEncontradoException;
import com.foro.usuarios.exception.SolicitudInvalidaException;
import com.foro.usuarios.model.CodigoRecuperacion;
import com.foro.usuarios.model.Usuario;
import com.foro.usuarios.repository.CodigoRecuperacionRepository;
import com.foro.usuarios.repository.UsuarioRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Slf4j
@Service
public class AuthServiceImpl implements AuthService {

    static final long MINUTOS_CODIGO = 15;

    private final SecureRandom aleatorio = new SecureRandom();

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private CodigoRecuperacionRepository codigoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Value("${app.jwt.expiracion-minutos}")
    private long expiracionMinutos;

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest credenciales) {
        // El mismo campo acepta el nombre de usuario o el correo
        String identificador = credenciales.nombreUsuario().trim();
        Usuario usuario = buscarPorNombreOCorreo(identificador)
                .filter(encontrado -> passwordEncoder.matches(credenciales.clave(), encontrado.getClaveHash()))
                .orElseThrow(() -> {
                    log.warn("Inicio de sesion rechazado para '{}': credenciales invalidas", identificador);
                    return new CredencialesInvalidasException("Usuario o clave incorrectos");
                });

        if (!usuario.getActivo()) {
            log.warn("Inicio de sesion rechazado para '{}': cuenta desactivada", usuario.getNombreUsuario());
            throw new CredencialesInvalidasException("La cuenta esta desactivada");
        }

        String rol = usuario.getRol().getNombre();
        log.info("Inicio de sesion correcto: id={}, nombreUsuario={}, rol={}", usuario.getId(), usuario.getNombreUsuario(), rol);
        return new LoginResponse(generarToken(usuario, rol), "Bearer", expiracionMinutos,
                usuario.getId(), usuario.getNombreUsuario(), rol);
    }

    @Override
    @Transactional
    public RecuperarResponse recuperar(RecuperarRequest solicitud) {
        Usuario usuario = buscarPorCorreo(solicitud.correo());

        // Solo queda vigente el ultimo codigo pedido
        codigoRepository.findByUsuarioIdAndUsadoFalse(usuario.getId()).forEach(anterior -> anterior.setUsado(true));

        CodigoRecuperacion codigo = new CodigoRecuperacion();
        codigo.setUsuario(usuario);
        codigo.setCodigo("%06d".formatted(aleatorio.nextInt(1_000_000)));
        codigo.setFechaExpiracion(LocalDateTime.now().plusMinutes(MINUTOS_CODIGO));
        codigo.setUsado(false);
        codigoRepository.save(codigo);

        log.info("Codigo de recuperacion generado: usuario={}, vence={}", usuario.getNombreUsuario(),
                codigo.getFechaExpiracion());
        return new RecuperarResponse("Te enviamos un codigo de verificacion a " + usuario.getCorreo()
                + " (envio simulado)", codigo.getCodigo(), MINUTOS_CODIGO);
    }

    @Override
    @Transactional
    public MensajeResponse restablecer(RestablecerRequest solicitud) {
        Usuario usuario = buscarPorCorreo(solicitud.correo());
        CodigoRecuperacion codigo = codigoRepository
                .findFirstByUsuarioIdAndCodigoAndUsadoFalseOrderByFechaCreacionDesc(usuario.getId(), solicitud.codigo())
                .filter(encontrado -> encontrado.estaVigente(LocalDateTime.now()))
                .orElseThrow(() -> {
                    log.warn("Restablecimiento rechazado para '{}': codigo invalido o vencido", usuario.getNombreUsuario());
                    return new SolicitudInvalidaException("El codigo no es valido o ya vencio. Pide uno nuevo");
                });

        codigo.setUsado(true);
        usuario.setClaveHash(passwordEncoder.encode(solicitud.nuevaClave()));
        log.info("Clave restablecida con codigo: usuario={}", usuario.getNombreUsuario());
        return new MensajeResponse("Tu clave fue actualizada. Ya puedes iniciar sesion");
    }

    private Optional<Usuario> buscarPorNombreOCorreo(String identificador) {
        return usuarioRepository.findByNombreUsuario(identificador)
                .or(() -> usuarioRepository.findByCorreoIgnoreCase(identificador));
    }

    private Usuario buscarPorCorreo(String correo) {
        return usuarioRepository.findByCorreoIgnoreCase(correo.trim())
                .orElseThrow(() -> new RecursoNoEncontradoException("No hay ninguna cuenta registrada con el correo " + correo));
    }

    private String generarToken(Usuario usuario, String rol) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("ms-usuarios")
                .issuedAt(ahora)
                .expiresAt(ahora.plus(expiracionMinutos, ChronoUnit.MINUTES))
                .subject(usuario.getNombreUsuario())
                .claim("uid", usuario.getId())
                .claim("rol", rol)
                .build();
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
    }
}
