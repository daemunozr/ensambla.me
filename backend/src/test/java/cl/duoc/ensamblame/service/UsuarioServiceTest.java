package cl.duoc.ensamblame.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.duoc.ensamblame.dto.request.PerfilRequest;
import cl.duoc.ensamblame.dto.request.UsuarioRequest;
import cl.duoc.ensamblame.dto.response.UsuarioResponse;
import cl.duoc.ensamblame.exception.RecursoNoEncontradoException;
import cl.duoc.ensamblame.exception.ReglaNegocioException;
import cl.duoc.ensamblame.exception.SolicitudInvalidaException;
import cl.duoc.ensamblame.model.Comuna;
import cl.duoc.ensamblame.model.TipoUsuario;
import cl.duoc.ensamblame.model.Usuario;
import cl.duoc.ensamblame.repository.BoletaRepository;
import cl.duoc.ensamblame.repository.UsuarioRepository;
import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private BoletaRepository boletaRepository;

    @Mock
    private ComunaService comunaService;

    private UsuarioService servicio;

    // RUN del administrador que tiene la sesion en las pruebas de edicion y borrado.
    private static final String ADMIN = "190110222";

    private static final Comuna NUNOA = new Comuna("nunoa", "Nunoa");

    @BeforeEach
    void preparar() {
        servicio = new UsuarioService(usuarioRepository, passwordEncoder, boletaRepository, comunaService);
        // Tolerante: las pruebas que fallan antes de guardar no llegan a resolver la comuna.
        lenient().when(comunaService.buscar("nunoa")).thenReturn(NUNOA);
    }

    private UsuarioRequest request(String run, String correo) {
        return request(run, correo, "cliente123");
    }

    private UsuarioRequest request(String run, String correo, String contrasena) {
        return request(run, correo, contrasena, "nunoa");
    }

    private UsuarioRequest request(String run, String correo, String contrasena, String comuna) {
        return new UsuarioRequest(run, "Camila", "Soto Vera", correo, contrasena, null, comuna,
                "Irarrazaval 2550, Nunoa", TipoUsuario.CLIENTE);
    }

    @Test
    void crearCifraLaContrasenaAntesDeGuardar() {
        when(usuarioRepository.existsById("123456785")).thenReturn(false);
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("cliente123")).thenReturn("hash-bcrypt");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(llamada -> llamada.getArgument(0));

        servicio.crear(request("123456785", "camila@gmail.com"));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(guardado.capture());
        assertEquals("hash-bcrypt", guardado.getValue().getContrasena());
    }

    @Test
    void laRespuestaNoIncluyeLaContrasena() {
        when(usuarioRepository.existsById("123456785")).thenReturn(false);
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("cliente123")).thenReturn("hash-bcrypt");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(llamada -> llamada.getArgument(0));

        UsuarioResponse respuesta = servicio.crear(request("123456785", "camila@gmail.com"));

        assertEquals("123456785", respuesta.run());
        // El record de respuesta no tiene un campo para la contrasena.
        boolean tieneContrasena = Arrays.stream(UsuarioResponse.class.getRecordComponents())
                .anyMatch(campo -> campo.getName().equals("contrasena"));
        assertFalse(tieneContrasena);
    }

    @Test
    void crearConUnDigitoVerificadorIncorrectoLanzaSolicitudInvalida() {
        assertThrows(SolicitudInvalidaException.class, () -> servicio.crear(request("123456786", "camila@gmail.com")));

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void crearSinContrasenaLanzaSolicitudInvalida() {
        assertThrows(SolicitudInvalidaException.class, () -> servicio.crear(request("123456785", "camila@gmail.com", null)));
        assertThrows(SolicitudInvalidaException.class, () -> servicio.crear(request("123456785", "camila@gmail.com", " ")));

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void crearConUnRunRepetidoLanzaConflicto() {
        when(usuarioRepository.existsById("123456785")).thenReturn(true);

        assertThrows(ReglaNegocioException.class, () -> servicio.crear(request("123456785", "camila@gmail.com")));

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void crearConUnCorreoRepetidoLanzaConflicto() {
        Usuario otro = new Usuario();
        otro.setRun("190110222");
        when(usuarioRepository.existsById("123456785")).thenReturn(false);
        when(usuarioRepository.findByCorreo("admin@duoc.cl")).thenReturn(Optional.of(otro));

        assertThrows(ReglaNegocioException.class, () -> servicio.crear(request("123456785", "admin@duoc.cl")));

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void actualizarPuedeConservarSuPropioCorreo() {
        Usuario existente = new Usuario();
        existente.setRun("123456785");
        existente.setCorreo("camila@gmail.com");
        when(usuarioRepository.findById("123456785")).thenReturn(Optional.of(existente));
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.of(existente));
        when(passwordEncoder.encode("cliente123")).thenReturn("hash-bcrypt");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(llamada -> llamada.getArgument(0));

        UsuarioResponse respuesta = servicio.actualizar("123456785", request("123456785", "camila@gmail.com"), ADMIN);

        assertEquals("camila@gmail.com", respuesta.correo());
    }

    @Test
    void actualizarSinContrasenaConservaLaActual() {
        Usuario existente = new Usuario();
        existente.setRun("123456785");
        existente.setContrasena("hash-actual");
        existente.setTipoUsuario(TipoUsuario.CLIENTE);
        when(usuarioRepository.findById("123456785")).thenReturn(Optional.of(existente));
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.of(existente));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(llamada -> llamada.getArgument(0));

        servicio.actualizar("123456785", request("123456785", "camila@gmail.com", null), ADMIN);

        assertEquals("hash-actual", existente.getContrasena());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void actualizarConContrasenaNuevaLaCifra() {
        Usuario existente = new Usuario();
        existente.setRun("123456785");
        existente.setContrasena("hash-actual");
        existente.setTipoUsuario(TipoUsuario.CLIENTE);
        when(usuarioRepository.findById("123456785")).thenReturn(Optional.of(existente));
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.of(existente));
        when(passwordEncoder.encode("nueva123")).thenReturn("hash-nuevo");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(llamada -> llamada.getArgument(0));

        servicio.actualizar("123456785", request("123456785", "camila@gmail.com", "nueva123"), ADMIN);

        assertEquals("hash-nuevo", existente.getContrasena());
    }

    @Test
    void elCorreoSeGuardaEnMinusculasYSinEspacios() {
        when(usuarioRepository.existsById("123456785")).thenReturn(false);
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("cliente123")).thenReturn("hash-bcrypt");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(llamada -> llamada.getArgument(0));

        UsuarioResponse respuesta = servicio.crear(request("123456785", " Camila@GMAIL.com "));

        assertEquals("camila@gmail.com", respuesta.correo());
    }

    @Test
    void nadiePuedeCambiarElRolDeSuPropiaCuenta() {
        Usuario admin = new Usuario();
        admin.setRun(ADMIN);
        admin.setTipoUsuario(TipoUsuario.ADMIN);
        when(usuarioRepository.findById(ADMIN)).thenReturn(Optional.of(admin));

        // request() pide el rol CLIENTE.
        assertThrows(ReglaNegocioException.class, () -> servicio.actualizar(ADMIN, request(ADMIN, "admin@duoc.cl"), ADMIN));

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void laPropiaCuentaSePuedeEditarSiConservaElRol() {
        Usuario cliente = new Usuario();
        cliente.setRun("123456785");
        cliente.setTipoUsuario(TipoUsuario.CLIENTE);
        when(usuarioRepository.findById("123456785")).thenReturn(Optional.of(cliente));
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.of(cliente));
        when(passwordEncoder.encode("cliente123")).thenReturn("hash-bcrypt");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(llamada -> llamada.getArgument(0));

        UsuarioResponse respuesta = servicio.actualizar("123456785", request("123456785", "camila@gmail.com"), "123456785");

        assertEquals(TipoUsuario.CLIENTE, respuesta.tipoUsuario());
    }

    @Test
    void eliminarUnUsuarioConBoletasLanzaConflictoYNoLoBorra() {
        Usuario existente = new Usuario();
        existente.setRun("123456785");
        when(usuarioRepository.findById("123456785")).thenReturn(Optional.of(existente));
        when(boletaRepository.existsByUsuarioRun("123456785")).thenReturn(true);

        assertThrows(ReglaNegocioException.class, () -> servicio.eliminar("123456785", ADMIN));

        verify(usuarioRepository, never()).delete(any());
    }

    @Test
    void eliminarUnUsuarioSinBoletasLoBorra() {
        Usuario existente = new Usuario();
        existente.setRun("123456785");
        when(usuarioRepository.findById("123456785")).thenReturn(Optional.of(existente));

        servicio.eliminar("123456785", ADMIN);

        verify(usuarioRepository).delete(existente);
    }

    @Test
    void nadiePuedeEliminarSuPropiaCuenta() {
        Usuario admin = new Usuario();
        admin.setRun(ADMIN);
        when(usuarioRepository.findById(ADMIN)).thenReturn(Optional.of(admin));

        assertThrows(ReglaNegocioException.class, () -> servicio.eliminar(ADMIN, ADMIN));

        verify(usuarioRepository, never()).delete(any());
    }

    // --- Edicion del perfil propio ---

    private Usuario cuenta() {
        Usuario u = new Usuario();
        u.setRun("123456785");
        u.setNombre("Camila");
        u.setCorreo("camila@gmail.com");
        u.setContrasena("hash-actual");
        u.setTipoUsuario(TipoUsuario.CLIENTE);
        return u;
    }

    private PerfilRequest perfil(String correo, String actual, String nueva) {
        return perfil(correo, actual, nueva, "nunoa");
    }

    private PerfilRequest perfil(String correo, String actual, String nueva, String comuna) {
        return new PerfilRequest("Camila", "Soto", correo, null, comuna, "Av. Nueva 100", actual, nueva);
    }

    @Test
    void elPerfilCambiaLosDatosPeroNuncaElRolNiElRun() {
        Usuario u = cuenta();
        when(usuarioRepository.findById("123456785")).thenReturn(Optional.of(u));
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.of(u));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(llamada -> llamada.getArgument(0));

        UsuarioResponse respuesta = servicio.actualizarPerfil("123456785", perfil("camila@gmail.com", null, null));

        assertEquals("Av. Nueva 100", respuesta.direccion());
        assertEquals(TipoUsuario.CLIENTE, respuesta.tipoUsuario());
        assertEquals("123456785", respuesta.run());
        assertEquals("hash-actual", u.getContrasena());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void elPerfilNoPuedeTomarElCorreoDeOtraCuenta() {
        Usuario otra = cuenta();
        otra.setRun("187654321");
        when(usuarioRepository.findById("123456785")).thenReturn(Optional.of(cuenta()));
        when(usuarioRepository.findByCorreo("bodega@duoc.cl")).thenReturn(Optional.of(otra));

        assertThrows(ReglaNegocioException.class,
                () -> servicio.actualizarPerfil("123456785", perfil("bodega@duoc.cl", null, null)));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void cambiarLaContrasenaExigeLaActual() {
        when(usuarioRepository.findById("123456785")).thenReturn(Optional.of(cuenta()));
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.empty());
        when(passwordEncoder.matches("equivocada", "hash-actual")).thenReturn(false);

        assertThrows(SolicitudInvalidaException.class,
                () -> servicio.actualizarPerfil("123456785", perfil("camila@gmail.com", "equivocada", "nueva1234")));
        assertThrows(SolicitudInvalidaException.class,
                () -> servicio.actualizarPerfil("123456785", perfil("camila@gmail.com", null, "nueva1234")));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void laContrasenaNuevaDebeSerDistintaDeLaActual() {
        when(usuarioRepository.findById("123456785")).thenReturn(Optional.of(cuenta()));
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.empty());
        when(passwordEncoder.matches("cliente123", "hash-actual")).thenReturn(true);

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> servicio.actualizarPerfil("123456785", perfil("camila@gmail.com", "cliente123", "cliente123")));
        assertEquals("La contrasena nueva debe ser distinta de la actual.", error.getMessage());
        verify(passwordEncoder, never()).encode(any());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void conLaContrasenaActualCorrectaSeGuardaLaNuevaCifrada() {
        Usuario u = cuenta();
        when(usuarioRepository.findById("123456785")).thenReturn(Optional.of(u));
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("cliente123", "hash-actual")).thenReturn(true);
        when(passwordEncoder.encode("nueva1234")).thenReturn("hash-nuevo");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(llamada -> llamada.getArgument(0));

        servicio.actualizarPerfil("123456785", perfil("camila@gmail.com", "cliente123", "nueva1234"));

        assertEquals("hash-nuevo", u.getContrasena());
    }

    // --- Comuna ---

    @Test
    void laRespuestaTraeElCodigoDeLaComunaYNingunaRegion() {
        when(usuarioRepository.existsById("123456785")).thenReturn(false);
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("cliente123")).thenReturn("hash-bcrypt");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(llamada -> llamada.getArgument(0));

        UsuarioResponse respuesta = servicio.crear(request("123456785", "camila@gmail.com"));

        assertEquals("nunoa", respuesta.comuna());
        // La region no se modela: del despacho se encarga una empresa de logistica que ya la conoce.
        boolean tieneRegion = Arrays.stream(UsuarioResponse.class.getRecordComponents())
                .anyMatch(campo -> campo.getName().equals("region"));
        assertFalse(tieneRegion);
    }

    @Test
    void crearConUnaComunaInexistenteLanzaNoEncontradoYNoGuarda() {
        when(usuarioRepository.existsById("123456785")).thenReturn(false);
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.empty());
        when(comunaService.buscar("xx")).thenThrow(new RecursoNoEncontradoException("No existe la comuna xx."));

        assertThrows(RecursoNoEncontradoException.class,
                () -> servicio.crear(request("123456785", "camila@gmail.com", "cliente123", "xx")));

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void actualizarElPerfilConUnaComunaInexistenteLanzaNoEncontradoYNoGuarda() {
        when(usuarioRepository.findById("123456785")).thenReturn(Optional.of(cuenta()));
        when(usuarioRepository.findByCorreo("camila@gmail.com")).thenReturn(Optional.empty());
        when(comunaService.buscar("xx")).thenThrow(new RecursoNoEncontradoException("No existe la comuna xx."));

        assertThrows(RecursoNoEncontradoException.class,
                () -> servicio.actualizarPerfil("123456785", perfil("camila@gmail.com", null, null, "xx")));

        verify(usuarioRepository, never()).save(any());
    }
}
