package cl.duoc.ensamblame.service;

import cl.duoc.ensamblame.dto.request.LoginRequest;
import cl.duoc.ensamblame.dto.request.RefreshRequest;
import cl.duoc.ensamblame.dto.request.RegistroRequest;
import cl.duoc.ensamblame.dto.request.UsuarioRequest;
import cl.duoc.ensamblame.dto.response.TokenResponse;
import cl.duoc.ensamblame.dto.response.UsuarioResponse;
import cl.duoc.ensamblame.exception.TokenInvalidoException;
import cl.duoc.ensamblame.model.Sesion;
import cl.duoc.ensamblame.model.TipoUsuario;
import cl.duoc.ensamblame.model.Usuario;
import cl.duoc.ensamblame.repository.SesionRepository;
import cl.duoc.ensamblame.repository.UsuarioRepository;
import cl.duoc.ensamblame.security.JwtService;
import cl.duoc.ensamblame.security.JwtService.Renovacion;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final String SESION_INVALIDA = "La sesion ya no es valida. Inicia sesion de nuevo.";

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarioRepository;
    private final SesionRepository sesionRepository;
    private final UsuarioService usuarioService;
    private final JwtService jwtService;

    public AuthService(AuthenticationManager authenticationManager, UsuarioRepository usuarioRepository,
            SesionRepository sesionRepository, UsuarioService usuarioService, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.usuarioRepository = usuarioRepository;
        this.sesionRepository = sesionRepository;
        this.usuarioService = usuarioService;
        this.jwtService = jwtService;
    }

    /** Valida correo y contrasena (BCrypt), abre una sesion y entrega los tokens. El mismo error sirve para ambos fallos. */
    @Transactional
    public TokenResponse login(LoginRequest request) {
        String correo = UsuarioService.normalizarCorreo(request.correo());
        try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(correo, request.contrasena()));
        } catch (AuthenticationException e) {
            throw new BadCredentialsException("Correo o contrasena incorrectos.");
        }
        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new BadCredentialsException("Correo o contrasena incorrectos."));
        String jti = nuevoJti();
        Sesion sesion = new Sesion(usuario, jti, Instant.now().plus(jwtService.vidaRenovacion()));
        sesionRepository.save(sesion);
        return aTokens(usuario, sesion.getId(), jti);
    }

    /** El registro publico siempre crea un Cliente, sin importar lo que mande el cuerpo. */
    public UsuarioResponse registro(RegistroRequest request) {
        return usuarioService.crear(new UsuarioRequest(request.run(), request.nombre(), request.apellidos(),
                request.correo(), request.contrasena(), request.fechaNacimiento(), request.comuna(),
                request.direccion(), TipoUsuario.CLIENTE));
    }

    /**
     * Canjea un token de renovacion por tokens nuevos, y lo hace una sola vez: el cambio del jti vigente es lo
     * primero que se ejecuta y es atomico, asi que de dos peticiones con el mismo token solo una lo logra. Si el
     * token no es el vigente (ya se uso, o la sesion se cerro o vencio) se borra la sesion entera y se responde
     * 401: quien tenga la copia robada y quien tenga la original quedan fuera. noRollbackFor deja que ese borrado
     * se confirme aunque se lance la excepcion. El rol se toma de la base.
     */
    @Transactional(noRollbackFor = TokenInvalidoException.class)
    public TokenResponse refresh(RefreshRequest request) {
        Renovacion renovacion = jwtService.leerRenovacion(request.refreshToken());
        Instant ahora = Instant.now();
        String jti = nuevoJti();
        int cambiadas = sesionRepository.rotar(renovacion.sesion(), renovacion.jti(), jti,
                ahora.plus(jwtService.vidaRenovacion()), ahora);
        if (cambiadas == 0) {
            sesionRepository.cerrar(renovacion.sesion());
            throw new TokenInvalidoException(SESION_INVALIDA);
        }
        Usuario usuario = usuarioRepository.findById(renovacion.run())
                .orElseThrow(() -> new TokenInvalidoException(SESION_INVALIDA));
        return aTokens(usuario, renovacion.sesion(), jti);
    }

    /**
     * Cierra la sesion del token de renovacion. Es idempotente y no delata nada: un token ilegible, vencido o de una
     * sesion que ya no existe responde igual que uno valido. Basta con que la firma sea correcta, aunque el token
     * ya no sea el vigente: quien lo tiene pudo cerrar la sesion de todos modos reutilizandolo.
     */
    @Transactional
    public void logout(RefreshRequest request) {
        try {
            sesionRepository.cerrar(jwtService.leerRenovacion(request.refreshToken()).sesion());
        } catch (TokenInvalidoException e) {
            // Nada que cerrar.
        }
    }

    private static String nuevoJti() {
        return UUID.randomUUID().toString();
    }

    private TokenResponse aTokens(Usuario usuario, String sesion, String jti) {
        return new TokenResponse(jwtService.generarAcceso(usuario), jwtService.generarRenovacion(usuario, sesion, jti),
                "Bearer", jwtService.segundosDeAcceso(), usuario.getRun(), usuario.getNombre(),
                usuario.getTipoUsuario());
    }
}
