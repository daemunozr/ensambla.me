package cl.duoc.ensamblame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Arranca la aplicacion completa (JPA, CargaInicial, seguridad y springdoc) con H2 en memoria y
 * revisa la especificacion OpenAPI que publica. Tambien recorre login -> token -> consulta real, y
 * prueba la configuracion de Jackson de application.yml, que las pruebas de controlador con
 * MockMvc standalone no cargan.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:swagger;MODE=MariaDB;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secreto=secreto-de-prueba-con-mas-de-treinta-y-dos-caracteres"})
class SwaggerTest {

    private static final List<String> RUTAS = List.of(
            "/api/v1/auth/login", "/api/v1/auth/registro", "/api/v1/auth/refresh", "/api/v1/auth/logout",
            "/api/v1/categorias", "/api/v1/categorias/{codigo}",
            "/api/v1/comunas",
            "/api/v1/productos", "/api/v1/productos/{sku}",
            "/api/v1/usuarios", "/api/v1/usuarios/me", "/api/v1/usuarios/{run}",
            "/api/v1/boletas", "/api/v1/boletas/{numero}");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper mapper;

    private JsonNode especificacion() throws Exception {
        String cuerpo = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(cuerpo);
    }

    @Test
    void laEspecificacionYLaInterfazSePublicanSinToken() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void laEspecificacionDocumentaTodasLasRutasDeLaApi() throws Exception {
        JsonNode paths = especificacion().get("paths");
        List<String> publicadas = new ArrayList<>();
        publicadas.addAll(paths.propertyNames());
        assertThat(publicadas).containsExactlyInAnyOrderElementsOf(RUTAS);
    }

    @Test
    void laEspecificacionDeclaraElEsquemaBearerYElCuerpoDeError() throws Exception {
        JsonNode raiz = especificacion();
        assertThat(raiz.at("/info/title").asText()).isEqualTo("Ensambla.me API");
        assertThat(raiz.at("/components/securitySchemes/bearerAuth/scheme").asText()).isEqualTo("bearer");
        assertThat(raiz.at("/components/schemas/ErrorResponse").isMissingNode()).isFalse();
    }

    @Test
    void todaOperacionTieneResumenYSusErroresUsanErrorResponse() throws Exception {
        JsonNode paths = especificacion().get("paths");
        paths.forEach(ruta -> ruta.forEach(operacion -> {
            assertThat(operacion.path("summary").asText()).as("summary de %s", operacion).isNotBlank();
            operacion.get("responses").properties().forEach(entrada -> {
                if (entrada.getKey().startsWith("4") || entrada.getKey().startsWith("5")) {
                    assertThat(entrada.getValue().at("/content/application~1json/schema/$ref").asText())
                            .as("cuerpo del %s en %s", entrada.getKey(), operacion.path("summary").asText())
                            .endsWith("/ErrorResponse");
                }
            });
        }));
    }

    /** Rutas privadas que exigen el rol ADMIN: con otro rol responden 403. */
    private static final String[][] SOLO_ADMIN = {
            {"/api/v1/usuarios", "get"}, {"/api/v1/usuarios/{run}", "delete"},
            {"/api/v1/categorias", "post"}, {"/api/v1/categorias/{codigo}", "delete"},
            {"/api/v1/productos", "post"}, {"/api/v1/productos/{sku}", "put"}};

    /** Rutas privadas que sirven a cualquier rol con sesion: el 403 no puede ocurrir. */
    private static final String[][] CUALQUIER_ROL = {
            {"/api/v1/usuarios/me", "get"}, {"/api/v1/usuarios/me", "put"},
            {"/api/v1/boletas", "get"}, {"/api/v1/boletas/{numero}", "get"}};

    @Test
    void lasRutasPrivadasDeclaranSeguridadYDocumentan401() throws Exception {
        JsonNode paths = especificacion().get("paths");
        for (String[][] grupo : new String[][][] {SOLO_ADMIN, CUALQUIER_ROL}) {
            for (String[] privada : grupo) {
                JsonNode operacion = paths.get(privada[0]).get(privada[1]);
                assertThat(operacion.path("security").isEmpty()).as("security de %s %s", privada[1], privada[0]).isFalse();
                assertThat(operacion.at("/responses/401").isMissingNode()).as("401 de %s %s", privada[1], privada[0]).isFalse();
            }
        }
    }

    @Test
    void elDocumentaUn403SoloDondeElRolPuedeFaltar() throws Exception {
        JsonNode paths = especificacion().get("paths");
        for (String[] ruta : SOLO_ADMIN) {
            assertThat(paths.get(ruta[0]).get(ruta[1]).at("/responses/403").isMissingNode())
                    .as("403 de %s %s", ruta[1], ruta[0]).isFalse();
        }
        for (String[] ruta : CUALQUIER_ROL) {
            assertThat(paths.get(ruta[0]).get(ruta[1]).at("/responses/403").isMissingNode())
                    .as("403 de %s %s: cualquier rol con sesion puede usarla", ruta[1], ruta[0]).isTrue();
        }
    }

    /**
     * Lo que la especificacion dice debe ser lo que la API hace: cada operacion que exige sesion documenta un 403
     * exactamente cuando un LOGISTICA o un CLIENTE reales lo reciben. Asi, una ruta nueva (o una regla nueva en
     * SeguridadConfig) que no se refleje en la documentacion hace fallar esta prueba.
     */
    @Test
    void elDocumentado403CoincideConLoQueResponde() throws Exception {
        String logistica = tokenDe("bodega@duoc.cl", "bodega123");
        String cliente = tokenDe("camila@gmail.com", "cliente123");
        List<String> revisadas = new ArrayList<>();
        especificacion().get("paths").properties().forEach(ruta -> ruta.getValue().properties().forEach(metodo -> {
            JsonNode operacion = metodo.getValue();
            boolean exigeSesion = !operacion.path("security").isEmpty() && !operacion.path("security").toString().contains("{}");
            if (!exigeSesion) {
                return;
            }
            String url = ruta.getKey().replaceAll("\\{[^}]+}", "x");
            boolean documenta403 = !operacion.at("/responses/403").isMissingNode();
            boolean responde403 = List.of(logistica, cliente).stream().anyMatch(token -> {
                try {
                    return mockMvc.perform(request(HttpMethod.valueOf(metodo.getKey().toUpperCase()), url)
                                    .header("Authorization", "Bearer " + token)
                                    .contentType(MediaType.APPLICATION_JSON).content("{}"))
                            .andReturn().getResponse().getStatus() == 403;
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            assertThat(documenta403).as("403 de %s %s", metodo.getKey(), ruta.getKey()).isEqualTo(responde403);
            revisadas.add(metodo.getKey() + " " + ruta.getKey());
        }));
        // La revision cubre toda operacion privada, tambien las que no esten en las listas de arriba.
        for (String[][] grupo : new String[][][] {SOLO_ADMIN, CUALQUIER_ROL}) {
            for (String[] ruta : grupo) {
                assertThat(revisadas).contains(ruta[1] + " " + ruta[0]);
            }
        }
    }

    @Test
    void lasRutasPublicasNoDeclaranSeguridad() throws Exception {
        JsonNode paths = especificacion().get("paths");
        for (String[] publica : new String[][] {
                {"/api/v1/auth/login", "post"}, {"/api/v1/auth/registro", "post"}, {"/api/v1/auth/refresh", "post"},
                {"/api/v1/auth/logout", "post"},
                {"/api/v1/categorias", "get"}, {"/api/v1/comunas", "get"},
                {"/api/v1/productos", "get"}, {"/api/v1/productos/{sku}", "get"}}) {
            JsonNode operacion = paths.get(publica[0]).get(publica[1]);
            assertThat(operacion.path("security").isEmpty()).as("security de %s %s", publica[1], publica[0]).isTrue();
            assertThat(operacion.at("/responses/403").isMissingNode()).as("403 de %s %s", publica[1], publica[0]).isTrue();
        }
    }

    @Test
    void comprarAceptaTokenOpcionalYNoDocumentaUn403() throws Exception {
        JsonNode comprar = especificacion().at("/paths/~1api~1v1~1boletas/post");
        assertThat(comprar.at("/responses/403").isMissingNode()).isTrue();
        assertThat(comprar.at("/responses/401").isMissingNode()).isFalse();
        assertThat(comprar.get("security").toString()).contains("bearerAuth").contains("{}");
    }

    private String tokenDe(String correo, String contrasena) throws Exception {
        String login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"" + correo + "\",\"contrasena\":\"" + contrasena + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(login).get("accessToken").asText();
    }

    private String tokenDeAdmin() throws Exception {
        return tokenDe("admin@duoc.cl", "admin1234");
    }

    @Test
    void conUnLoginRealUnAdminVeLasTresBoletasDeLaCargaInicial() throws Exception {
        String token = tokenDeAdmin();

        mockMvc.perform(get("/api/v1/boletas").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    // --- Comunas (sin regiones) ---

    private static final String REGISTRO = """
            {"run": "%s", "nombre": "Prueba", "apellidos": "Comuna", "correo": "%s",
             "contrasena": "clave1234", %s "comuna": "%s", "direccion": "Calle 123"}
            """;

    @Test
    void laCargaInicialSiembraLas78ComunasYSeVenSinSesion() throws Exception {
        mockMvc.perform(get("/api/v1/comunas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(78))
                .andExpect(jsonPath("$[0].codigo").value("alto-hospicio"))
                .andExpect(jsonPath("$[0].nombre").value("Alto Hospicio"))
                .andExpect(jsonPath("$[0].region").doesNotExist());
    }

    @Test
    void laRespuestaDeUnUsuarioTraeLaComunaYNingunaRegion() throws Exception {
        String login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"camila@gmail.com\",\"contrasena\":\"cliente123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = mapper.readTree(login).get("accessToken").asText();

        mockMvc.perform(get("/api/v1/usuarios/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comuna").value("nunoa"))
                .andExpect(jsonPath("$.region").doesNotExist());
    }

    @Test
    void elRegistroAceptaUnaComunaConocidaEIgnoraUnaRegionLegada() throws Exception {
        // Un cliente anterior a este cambio aun puede mandar "region": se ignora, no rompe el registro.
        mockMvc.perform(post("/api/v1/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(REGISTRO.formatted("201112222", "legado@gmail.com", "\"region\": \"RM\",", "nunoa")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.comuna").value("nunoa"))
                .andExpect(jsonPath("$.region").doesNotExist());
    }

    @Test
    void elRegistroConUnaComunaInexistenteResponde404YNoCreaLaCuenta() throws Exception {
        mockMvc.perform(post("/api/v1/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(REGISTRO.formatted("203334443", "fantasma@gmail.com", "", "no-existe")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("No existe la comuna no-existe."));

        // Como la cuenta no se creo, el mismo RUN y correo se pueden registrar despues con una comuna valida.
        mockMvc.perform(post("/api/v1/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(REGISTRO.formatted("203334443", "fantasma@gmail.com", "", "santiago")))
                .andExpect(status().isCreated());
    }

    private int stockDe(String sku) throws Exception {
        return mapper.readTree(mockMvc.perform(get("/api/v1/productos/" + sku))
                .andReturn().getResponse().getContentAsString()).get("stock").asInt();
    }

    private static final String COMPRA_CON_LINEAS = """
            {"nombre": "Pedro", "correo": "pedro@gmail.com", "direccion": "Av. Matta 410",
             "comuna": "nunoa", "entrega": "RETIRO", "medioPago": "Tarjeta", "lineas": %s}
            """;

    @Test
    void unaCompraConUnaComunaInexistenteResponde404YNoDescuentaStock() throws Exception {
        int antes = stockDe("PER-KB-MECH");
        String compra = """
                {"nombre": "Pedro", "correo": "pedro@gmail.com", "direccion": "Av. Matta 410",
                 "comuna": "no-existe", "entrega": "DOMICILIO", "medioPago": "Tarjeta",
                 "lineas": [{"sku": "PER-KB-MECH", "cantidad": 1}]}
                """;

        mockMvc.perform(post("/api/v1/boletas").contentType(MediaType.APPLICATION_JSON).content(compra))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("No existe la comuna no-existe."));

        assertThat(stockDe("PER-KB-MECH")).isEqualTo(antes);
    }

    @Test
    void lineasDelMismoSkuQueDesbordanUnEnteroResponden400YNoCambianElStock() throws Exception {
        // Antes sumaban -2: la compra respondia 201 con total negativo y el stock subia.
        int antes = stockDe("CPU-R5-7600");
        String lineas = "[{\"sku\": \"CPU-R5-7600\", \"cantidad\": 2147483647},"
                + " {\"sku\": \"CPU-R5-7600\", \"cantidad\": 2147483647}]";

        mockMvc.perform(post("/api/v1/boletas").contentType(MediaType.APPLICATION_JSON)
                        .content(COMPRA_CON_LINEAS.formatted(lineas)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje")
                        .value("La cantidad total de CPU-R5-7600 no puede superar 2147483647 unidades."));

        assertThat(stockDe("CPU-R5-7600")).isEqualTo(antes);
    }

    @Test
    void unaCantidadFueraDelRangoDeUnEnteroResponde400() throws Exception {
        int antes = stockDe("CPU-R5-7600");
        String lineas = "[{\"sku\": \"CPU-R5-7600\", \"cantidad\": 2147483648}]";

        mockMvc.perform(post("/api/v1/boletas").contentType(MediaType.APPLICATION_JSON)
                        .content(COMPRA_CON_LINEAS.formatted(lineas)))
                .andExpect(status().isBadRequest());

        assertThat(stockDe("CPU-R5-7600")).isEqualTo(antes);
    }

    @Test
    void unEnteroConDecimalesResponde400EnVezDeTruncarse() throws Exception {
        String token = tokenDeAdmin();
        String[] cuerpos = {
            "{\"sku\":\"DEC-001\",\"nombre\":\"Prueba\",\"precio\":1000,\"descuento\":15.7,\"stock\":1,\"categoria\":\"cpu\"}",
            "{\"sku\":\"DEC-002\",\"nombre\":\"Prueba\",\"precio\":1000,\"stock\":1.9,\"categoria\":\"cpu\"}"};

        for (String cuerpo : cuerpos) {
            mockMvc.perform(post("/api/v1/productos").header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensaje").value("El cuerpo de la solicitud no es valido."));
        }
    }

    @Test
    void unSkuQueRompeLaRutaResponde400EnVezDeCrearUnProductoQueNadieAlcanza() throws Exception {
        String token = tokenDeAdmin();
        // Antes respondia 201; despues GET, PUT y DELETE de /productos/{sku} daban 400 o 401.
        for (String sku : new String[] {"A/B C?x", "a%b"}) {
            String cuerpo = "{\"sku\":\"" + sku + "\",\"nombre\":\"Prueba\",\"precio\":1000,\"stock\":1,\"categoria\":\"cpu\"}";

            mockMvc.perform(post("/api/v1/productos").header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errores.sku")
                            .value("El SKU solo admite letras, numeros, guiones y guiones bajos."));
        }
    }

    @Test
    void unMetodoNoPermitidoResponde405ConElFormatoDeErrorDeLaApi() throws Exception {
        // Spring lo respondia como application/problem+json, sin "mensaje".
        mockMvc.perform(delete("/api/v1/auth/login"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", "POST"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.estado").value(405))
                .andExpect(jsonPath("$.mensaje").value("Este metodo no esta permitido en la ruta. Metodos permitidos: POST."))
                .andExpect(jsonPath("$.errores").isEmpty());
    }

    @Test
    void unTipoDeContenidoNoSoportadoResponde415ConElFormatoDeErrorDeLaApi() throws Exception {
        String token = tokenDeAdmin();

        mockMvc.perform(post("/api/v1/productos").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.TEXT_PLAIN).content("hola"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(header().exists("Accept"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.estado").value(415))
                .andExpect(jsonPath("$.mensaje").value("El tipo de contenido no esta soportado. Usa application/json."));
    }

    @Test
    void unaRespuestaQueLaApiNoProduceResponde406PeroElCuerpoSigueSiendoJson() throws Exception {
        // El cliente pide XML: no hay con que escribirlo, pero el error se entrega igual como JSON.
        mockMvc.perform(get("/api/v1/productos").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isNotAcceptable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.estado").value(406))
                .andExpect(jsonPath("$.mensaje").value("La API solo responde application/json."));
    }

    // CORS con el valor por defecto del application.yml: esta clase no fija app.cors.origen, a diferencia de
    // SeguridadWebTest. Con solo el 5173, la tienda servida en Docker (8081) no podia llamar a una API levantada
    // con mvn spring-boot:run: el preflight daba 403.

    @Test
    void elFrontendEnDockerYElDeViteEstanPermitidosPorDefecto() throws Exception {
        for (String origen : new String[] {"http://localhost:8081", "http://localhost:5173"}) {
            mockMvc.perform(options("/api/v1/productos")
                            .header("Origin", origen)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "authorization,content-type"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", origen));
        }
    }

    @Test
    void lasRespuestasRealesTambienLlevanLaCabeceraCorsDelFrontendEnDocker() throws Exception {
        // El navegador la exige en la respuesta de la peticion, no solo en el preflight.
        mockMvc.perform(get("/api/v1/categorias").header("Origin", "http://localhost:8081"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:8081"));
    }

    @Test
    void otrosOrigenesSiguenBloqueadosAunqueSeanLocales() throws Exception {
        // 127.0.0.1 es otro origen distinto de localhost para el navegador.
        for (String origen : new String[] {"http://127.0.0.1:5173", "http://localhost:3000", "http://sitio-ajeno.com"}) {
            mockMvc.perform(options("/api/v1/productos")
                            .header("Origin", origen)
                            .header("Access-Control-Request-Method", "POST"))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void laEspecificacionPublicaElPatronDelSku() throws Exception {
        String patron = especificacion().at("/components/schemas/ProductoRequest/properties/sku/pattern").asText();

        assertThat(patron).isEqualTo("[A-Za-z0-9_-]*");
    }
}
