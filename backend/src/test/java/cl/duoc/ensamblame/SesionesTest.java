package cl.duoc.ensamblame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.duoc.ensamblame.model.Sesion;
import cl.duoc.ensamblame.repository.SesionRepository;
import cl.duoc.ensamblame.repository.UsuarioRepository;
import cl.duoc.ensamblame.service.LimpiezaDeSesiones;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * El ciclo de vida de una sesion por HTTP, con la aplicacion completa (filtro de seguridad, JPA y H2 en
 * memoria): el token de renovacion se usa una sola vez, reutilizarlo cierra la sesion entera y el logout la
 * revoca. Antes el token viejo seguia valiendo siete dias y dos emitidos en el mismo segundo eran identicos.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:sesiones;MODE=MariaDB;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secreto=secreto-de-prueba-con-mas-de-treinta-y-dos-caracteres"})
class SesionesTest {

    private static final String SESION_INVALIDA = "La sesion ya no es valida. Inicia sesion de nuevo.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private SesionRepository sesiones;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private LimpiezaDeSesiones limpieza;

    private JsonNode login(String correo, String contrasena) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\": \"" + correo + "\", \"contrasena\": \"" + contrasena + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(cuerpo);
    }

    private JsonNode loginDeCamila() throws Exception {
        return login("camila@gmail.com", "cliente123");
    }

    private MvcResult renovar(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\": \"" + refreshToken + "\"}")).andReturn();
    }

    private int estadoDeRenovar(String refreshToken) throws Exception {
        return renovar(refreshToken).getResponse().getStatus();
    }

    private int estadoDeLogout(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/logout").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"" + refreshToken + "\"}"))
                .andReturn().getResponse().getStatus();
    }

    @Test
    void renovarEntregaTokensNuevosQueSirven() throws Exception {
        JsonNode inicial = loginDeCamila();
        String r0 = inicial.get("refreshToken").asText();

        MvcResult renovacion = renovar(r0);

        assertThat(renovacion.getResponse().getStatus()).isEqualTo(200);
        JsonNode nuevos = mapper.readTree(renovacion.getResponse().getContentAsString());
        // Aunque se renueve en el mismo segundo del login, el token nuevo no puede ser el viejo.
        assertThat(nuevos.get("refreshToken").asText()).isNotEqualTo(r0);
        mockMvc.perform(get("/api/v1/usuarios/me").header("Authorization", "Bearer " + nuevos.get("accessToken").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correo").value("camila@gmail.com"));
        assertThat(estadoDeRenovar(nuevos.get("refreshToken").asText())).isEqualTo(200);
    }

    @Test
    void reusarUnTokenYaUsadoCierraLaSesionEntera() throws Exception {
        String r0 = loginDeCamila().get("refreshToken").asText();
        String r1 = mapper.readTree(renovar(r0).getResponse().getContentAsString()).get("refreshToken").asText();

        // Alguien presenta de nuevo el token que ya se uso (el atacante o la victima): ambos quedan fuera.
        MvcResult reuso = renovar(r0);
        assertThat(reuso.getResponse().getStatus()).isEqualTo(401);
        assertThat(mapper.readTree(reuso.getResponse().getContentAsString()).get("mensaje").asText())
                .isEqualTo(SESION_INVALIDA);

        assertThat(estadoDeRenovar(r1)).as("el token nuevo tambien deja de servir").isEqualTo(401);
    }

    @Test
    void elLogoutRevocaLaSesion() throws Exception {
        String r0 = loginDeCamila().get("refreshToken").asText();

        assertThat(estadoDeLogout(r0)).isEqualTo(204);

        assertThat(estadoDeRenovar(r0)).isEqualTo(401);
    }

    @Test
    void elLogoutRevocaTambienLaSesionSiSeUsaUnTokenYaRenovado() throws Exception {
        String r0 = loginDeCamila().get("refreshToken").asText();
        String r1 = mapper.readTree(renovar(r0).getResponse().getContentAsString()).get("refreshToken").asText();

        assertThat(estadoDeLogout(r1)).isEqualTo(204);

        assertThat(estadoDeRenovar(r1)).isEqualTo(401);
    }

    @Test
    void elLogoutEsIdempotenteYNoDelataSiElTokenServia() throws Exception {
        String r0 = loginDeCamila().get("refreshToken").asText();

        assertThat(estadoDeLogout(r0)).isEqualTo(204);
        assertThat(estadoDeLogout(r0)).as("ya revocada").isEqualTo(204);
        assertThat(estadoDeLogout("esto-no-es-un-token")).isEqualTo(204);
        mockMvc.perform(post("/api/v1/auth/logout").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void dosSesionesDeLaMismaCuentaSonIndependientes() throws Exception {
        String a = loginDeCamila().get("refreshToken").asText();
        String b = loginDeCamila().get("refreshToken").asText();

        assertThat(estadoDeLogout(a)).isEqualTo(204);

        assertThat(estadoDeRenovar(a)).isEqualTo(401);
        assertThat(estadoDeRenovar(b)).as("cerrar una sesion no cierra la otra").isEqualTo(200);
    }

    @Test
    void unTokenDeAccesoNoSirveNiParaRenovarNiParaElLogout() throws Exception {
        String acceso = loginDeCamila().get("accessToken").asText();

        assertThat(estadoDeRenovar(acceso)).isEqualTo(401);
        // El logout no revela nada: con un token que no es de renovacion responde igual 204 y no cierra nada.
        assertThat(estadoDeLogout(acceso)).isEqualTo(204);
    }

    @Test
    void eliminarUnaCuentaConSesionActivaFuncionaYSuTokenDeRenovacionDejaDeServir() throws Exception {
        String registro = """
                {"run": "111111111", "nombre": "Ana", "apellidos": "Pinto Diaz", "correo": "ana@gmail.com",
                 "contrasena": "ana1234", "comuna": "santiago", "direccion": "Calle 123"}
                """;
        mockMvc.perform(post("/api/v1/auth/registro").contentType(MediaType.APPLICATION_JSON).content(registro))
                .andExpect(status().isCreated());
        String ana = login("ana@gmail.com", "ana1234").get("refreshToken").asText();
        String admin = login("admin@duoc.cl", "admin1234").get("accessToken").asText();

        // La clave foranea de la sesion borra en cascada: no choca con la eliminacion de la cuenta.
        mockMvc.perform(delete("/api/v1/usuarios/111111111").header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());

        assertThat(estadoDeRenovar(ana)).isEqualTo(401);
    }

    @Test
    void unTokenDeUnaSesionVencidaNoSirveAunqueLaFilaSigaEnLaTabla() throws Exception {
        // La renovacion comprueba la fecha: la limpieza es solo orden, no una condicion de seguridad.
        String r0 = loginDeCamila().get("refreshToken").asText();
        List<Sesion> todas = sesiones.findAll();
        todas.forEach(s -> ReflectionTestUtils.setField(s, "expiraEn", Instant.now().minusSeconds(60)));
        sesiones.saveAll(todas);

        assertThat(estadoDeRenovar(r0)).isEqualTo(401);
    }

    @Test
    void laLimpiezaBorraLasSesionesVencidasYDejaLasVigentes() {
        Sesion vencida = new Sesion(usuarios.findById("123456785").orElseThrow(), "j-vencida", Instant.now().minusSeconds(60));
        Sesion vigente = new Sesion(usuarios.findById("123456785").orElseThrow(), "j-vigente", Instant.now().plusSeconds(3600));
        sesiones.save(vencida);
        sesiones.save(vigente);

        limpieza.purgarVencidas();

        assertThat(sesiones.existsById(vencida.getId())).isFalse();
        assertThat(sesiones.existsById(vigente.getId())).isTrue();
    }

    @Test
    void renovacionesSimultaneasConElMismoTokenSoloGananUna() throws Exception {
        String r0 = loginDeCamila().get("refreshToken").asText();
        int hilos = 8;
        ExecutorService pool = Executors.newFixedThreadPool(hilos);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<Integer>> resultados = new ArrayList<>();
        for (int i = 0; i < hilos; i++) {
            resultados.add(pool.submit(() -> {
                salida.await();
                return estadoDeRenovar(r0);
            }));
        }
        salida.countDown();
        int exitos = 0;
        for (Future<Integer> resultado : resultados) {
            if (resultado.get() == 200) {
                exitos++;
            }
        }
        pool.shutdown();

        assertThat(exitos).as("un token de renovacion se canjea una sola vez").isEqualTo(1);
    }
}
