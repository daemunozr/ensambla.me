package cl.duoc.ensamblame.security;

import cl.duoc.ensamblame.exception.TokenInvalidoException;
import cl.duoc.ensamblame.model.TipoUsuario;
import cl.duoc.ensamblame.model.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.function.Function;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Genera y verifica los tokens JWT (firma HS256). Hay dos tipos: el de acceso, de vida corta, que
 * viaja en cada peticion, y el de renovacion, mas largo, que solo sirve para pedir uno nuevo. El
 * claim "tipo" evita que uno se use en lugar del otro. El de renovacion lleva ademas la sesion a la
 * que pertenece (claim "sid") y su propio identificador (jti): asi AuthService puede aceptarlo una
 * sola vez, ya que la firma por si sola no puede saber si un token ya se uso.
 */
@Service
public class JwtService {

    private static final int MINIMO_BYTES_SECRETO = 32;
    private static final String ACCESO = "acceso";
    private static final String RENOVACION = "renovacion";

    /** Lo que identifica un token de renovacion: la cuenta, la sesion y el token concreto de esa sesion. */
    public record Renovacion(String run, String sesion, String jti) {
    }

    private final SecretKey clave;
    private final Duration vidaAcceso;
    private final Duration vidaRenovacion;

    public JwtService(@Value("${jwt.secreto}") String secreto,
            @Value("${jwt.acceso-minutos}") long accesoMinutos,
            @Value("${jwt.renovacion-dias}") long renovacionDias) {
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MINIMO_BYTES_SECRETO) {
            throw new IllegalStateException("JWT_SECRET debe medir al menos " + MINIMO_BYTES_SECRETO
                    + " caracteres para firmar con HS256.");
        }
        this.clave = Keys.hmacShaKeyFor(bytes);
        this.vidaAcceso = Duration.ofMinutes(accesoMinutos);
        this.vidaRenovacion = Duration.ofDays(renovacionDias);
    }

    public String generarAcceso(Usuario usuario) {
        return generar(usuario, ACCESO, vidaAcceso).compact();
    }

    /** El jti distingue este token de cualquier otro de la misma sesion, aunque se firmen en el mismo segundo. */
    public String generarRenovacion(Usuario usuario, String sesion, String jti) {
        return generar(usuario, RENOVACION, vidaRenovacion).id(jti).claim("sid", sesion).compact();
    }

    /** Vida del token de renovacion; AuthService la usa para fechar el vencimiento de la sesion. */
    public Duration vidaRenovacion() {
        return vidaRenovacion;
    }

    /** Segundos de vida del token de acceso, para que el cliente sepa cuando renovarlo. */
    public long segundosDeAcceso() {
        return vidaAcceso.toSeconds();
    }

    public UsuarioAutenticado leerAcceso(String token) {
        return leer(token, ACCESO, claims -> new UsuarioAutenticado(claims.get("run", String.class),
                claims.getSubject(), TipoUsuario.valueOf(claims.get("rol", String.class))));
    }

    /** Un token de renovacion sin sesion o sin jti (por ejemplo, uno emitido antes de existir las sesiones) no sirve. */
    public Renovacion leerRenovacion(String token) {
        return leer(token, RENOVACION, claims -> {
            String sesion = claims.get("sid", String.class);
            if (sesion == null || claims.getId() == null) {
                throw new IllegalArgumentException("Falta la sesion o el identificador del token.");
            }
            return new Renovacion(claims.get("run", String.class), sesion, claims.getId());
        });
    }

    private JwtBuilder generar(Usuario usuario, String tipo, Duration vida) {
        Date ahora = new Date();
        return Jwts.builder()
                .subject(usuario.getCorreo())
                .claim("run", usuario.getRun())
                .claim("rol", usuario.getTipoUsuario().name())
                .claim("tipo", tipo)
                .issuedAt(ahora)
                .expiration(new Date(ahora.getTime() + vida.toMillis()))
                // Sin el algoritmo, jjwt elige HS384 o HS512 segun el largo de la clave.
                .signWith(clave, Jwts.SIG.HS256);
    }

    // Verifica la firma y la fecha de expiracion, y que el token sea del tipo esperado.
    private <T> T leer(String token, String tipoEsperado, Function<Claims, T> convertir) {
        try {
            Claims claims = Jwts.parser().verifyWith(clave).build().parseSignedClaims(token).getPayload();
            if (!tipoEsperado.equals(claims.get("tipo", String.class))) {
                throw new TokenInvalidoException("El token no es de tipo " + tipoEsperado + ".");
            }
            return convertir.apply(claims);
        } catch (JwtException | IllegalArgumentException e) {
            // Firma alterada, token vencido o mal formado, o claims que faltan.
            throw new TokenInvalidoException("El token es invalido o esta vencido.");
        }
    }
}
