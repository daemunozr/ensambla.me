package cl.duoc.ensamblame.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import cl.duoc.ensamblame.exception.TokenInvalidoException;
import cl.duoc.ensamblame.model.TipoUsuario;
import cl.duoc.ensamblame.model.Usuario;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRETO = "secreto-de-prueba-con-mas-de-treinta-y-dos-caracteres";

    private final JwtService servicio = new JwtService(SECRETO, 15, 7);

    private Usuario camila() {
        Usuario usuario = new Usuario();
        usuario.setRun("123456785");
        usuario.setCorreo("camila@gmail.com");
        usuario.setTipoUsuario(TipoUsuario.CLIENTE);
        return usuario;
    }

    @Test
    void elTokenDeAccesoTraeQuienEsYSuRol() {
        String token = servicio.generarAcceso(camila());

        UsuarioAutenticado quien = servicio.leerAcceso(token);

        assertEquals("123456785", quien.run());
        assertEquals("camila@gmail.com", quien.correo());
        assertEquals(TipoUsuario.CLIENTE, quien.rol());
    }

    @Test
    void elTokenDeRenovacionNoSirveComoTokenDeAcceso() {
        String renovacion = servicio.generarRenovacion(camila(), "sesion-1", "jti-1");

        assertThrows(TokenInvalidoException.class, () -> servicio.leerAcceso(renovacion));
    }

    @Test
    void elTokenDeRenovacionTraeLaCuentaLaSesionYSuPropioIdentificador() {
        String token = servicio.generarRenovacion(camila(), "sesion-1", "jti-1");

        JwtService.Renovacion renovacion = servicio.leerRenovacion(token);

        assertEquals("123456785", renovacion.run());
        assertEquals("sesion-1", renovacion.sesion());
        assertEquals("jti-1", renovacion.jti());
    }

    @Test
    void dosTokensDeRenovacionEmitidosAlMismoTiempoSonDistintos() {
        // Sin el jti, dos tokens firmados en el mismo segundo para la misma cuenta eran identicos.
        String uno = servicio.generarRenovacion(camila(), "sesion-1", "jti-1");
        String otro = servicio.generarRenovacion(camila(), "sesion-1", "jti-2");

        assertNotEquals(uno, otro);
    }

    @Test
    void unTokenDeRenovacionSinSesionNiIdentificadorSeRechaza() {
        // Como los que se emitian antes de que existieran las sesiones: la firma es buena pero no sirven.
        String antiguo = Jwts.builder()
                .subject("camila@gmail.com")
                .claim("run", "123456785")
                .claim("rol", "CLIENTE")
                .claim("tipo", "renovacion")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(SECRETO.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();

        assertThrows(TokenInvalidoException.class, () -> servicio.leerRenovacion(antiguo));
    }

    @Test
    void informaLaVidaDelTokenDeRenovacion() {
        assertEquals(Duration.ofDays(7), servicio.vidaRenovacion());
    }

    @Test
    void elTokenDeAccesoNoSirveParaRenovar() {
        String acceso = servicio.generarAcceso(camila());

        assertThrows(TokenInvalidoException.class, () -> servicio.leerRenovacion(acceso));
    }

    @Test
    void unTokenVencidoSeRechaza() {
        JwtService yaVencido = new JwtService(SECRETO, -1, 7);
        String token = yaVencido.generarAcceso(camila());

        assertThrows(TokenInvalidoException.class, () -> servicio.leerAcceso(token));
    }

    @Test
    void unTokenConElContenidoAlteradoSeRechaza() {
        String token = servicio.generarAcceso(camila());
        // Cambia un caracter del contenido (segunda parte del token); la firma ya no coincide.
        int medio = token.indexOf('.') + 5;
        char otro = token.charAt(medio) == 'a' ? 'b' : 'a';
        String alterado = token.substring(0, medio) + otro + token.substring(medio + 1);

        assertThrows(TokenInvalidoException.class, () -> servicio.leerAcceso(alterado));
    }

    @Test
    void laFirmaEsSiempreHs256AunqueLaClaveSeaLarga() {
        // Sin indicarle el algoritmo, jjwt elige HS384 o HS512 cuando la clave mide 48 o 64 bytes o mas.
        for (String secreto : List.of(SECRETO, SECRETO + SECRETO)) {
            String token = new JwtService(secreto, 15, 7).generarAcceso(camila());
            String cabecera = new String(Base64.getUrlDecoder().decode(token.substring(0, token.indexOf('.'))),
                    StandardCharsets.UTF_8);

            assertEquals("{\"alg\":\"HS256\"}", cabecera);
        }
    }

    @Test
    void unTokenFirmadoConOtraClaveSeRechaza() {
        JwtService ajeno = new JwtService("otro-secreto-distinto-con-mas-de-treinta-y-dos-caracteres", 15, 7);
        String token = ajeno.generarAcceso(camila());

        assertThrows(TokenInvalidoException.class, () -> servicio.leerAcceso(token));
    }

    @Test
    void unTextoQueNoEsUnTokenSeRechaza() {
        assertThrows(TokenInvalidoException.class, () -> servicio.leerAcceso("esto-no-es-un-token"));
        assertThrows(TokenInvalidoException.class, () -> servicio.leerAcceso(""));
    }

    @Test
    void unSecretoCortoImpideArrancar() {
        assertThrows(IllegalStateException.class, () -> new JwtService("corto", 15, 7));
    }

    @Test
    void informaLosSegundosDeVidaDelTokenDeAcceso() {
        assertEquals(900, servicio.segundosDeAcceso());
    }
}
