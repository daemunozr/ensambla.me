package cl.duoc.ensamblame.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.exception.SnapshotIsolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

/**
 * La aplicacion completa (proxies de @Transactional y @Retryable incluidos) con H2 en memoria. H2 no
 * reproduce el choque de MariaDB 11.8, asi que ComunaService, que BoletaService.crear consulta al
 * comienzo de cada intento, es un espia que lanza el choque a pedido (un repositorio de Spring Data
 * es un proxy de interfaz y no admite llamar al metodo real). Se prueba que la compra se repite
 * entera y en una transaccion nueva, y que responde 409 cuando el choque no cede. Cada prueba usa un
 * SKU distinto para no depender del stock que dejan las otras.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:reintento;MODE=MariaDB;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secreto=secreto-de-prueba-con-mas-de-treinta-y-dos-caracteres"})
class BoletaReintentoTest {

    private static final String COMPRA = """
            {"nombre": "Pedro", "correo": "pedro@gmail.com", "direccion": "Av. Matta 410",
             "comuna": "nunoa", "entrega": "RETIRO", "medioPago": "Tarjeta",
             "lineas": [{"sku": "%s", "cantidad": %d}]}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @MockitoSpyBean
    private ComunaService comunaService;

    private static JpaSystemException choqueDeMariaDb() {
        return new JpaSystemException(new SnapshotIsolationException("could not execute statement",
                new SQLException("Record has changed since last read in table 'boletas'; try restarting transaction"),
                "insert into boletas"));
    }

    private int stockDe(String sku) throws Exception {
        return mapper.readTree(mockMvc.perform(get("/api/v1/productos/" + sku))
                .andReturn().getResponse().getContentAsString()).get("stock").asInt();
    }

    private int numeroDeBoletas() throws Exception {
        // La carga inicial deja 3 boletas; las que crean estas pruebas se cuentan contra ese punto de partida.
        return mapper.readTree(mockMvc.perform(get("/api/v1/boletas")
                        .header("Authorization", "Bearer " + tokenDeAdmin()))
                .andReturn().getResponse().getContentAsString()).size();
    }

    private String tokenDeAdmin() throws Exception {
        String login = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\": \"admin@duoc.cl\", \"contrasena\": \"admin1234\"}"))
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(login).get("accessToken").asText();
    }

    @Test
    void unChoqueTransitorioSeReintentaYLaCompraTerminaEn201ConElStockDescontadoUnaVez() throws Exception {
        int stockAntes = stockDe("COOL-AIR-TOWER");
        int boletasAntes = numeroDeBoletas();
        // El EntityManager que la transaccion en curso tiene ligado en cada intento.
        List<Object> sesiones = new ArrayList<>();
        // El primer intento falla; el segundo llama al metodo real.
        doAnswer(invocacion -> {
            sesiones.add(TransactionSynchronizationManager.getResource(entityManagerFactory));
            throw choqueDeMariaDb();
        }).doAnswer(invocacion -> {
            sesiones.add(TransactionSynchronizationManager.getResource(entityManagerFactory));
            return invocacion.callRealMethod();
        }).when(comunaService).buscar(any());

        mockMvc.perform(post("/api/v1/boletas").contentType(MediaType.APPLICATION_JSON)
                        .content(COMPRA.formatted("COOL-AIR-TOWER", 1)))
                .andExpect(status().isCreated());

        verify(comunaService, times(2)).buscar(any());
        // Cada intento es una transaccion nueva: si el reintento estuviera dentro de la transaccion, la
        // sesion seria la misma y la anterior habria quedado marcada para deshacer.
        assertThat(sesiones).hasSize(2).doesNotContainNull();
        assertThat(sesiones.get(0)).isNotSameAs(sesiones.get(1));
        assertThat(stockDe("COOL-AIR-TOWER")).isEqualTo(stockAntes - 1);
        assertThat(numeroDeBoletas()).isEqualTo(boletasAntes + 1);
    }

    @Test
    void siElChoquePersisteTrasLosReintentosResponde409YNoCambiaNada() throws Exception {
        int stockAntes = stockDe("GPU-RTX4060");
        int boletasAntes = numeroDeBoletas();
        doAnswer(invocacion -> {
            throw choqueDeMariaDb();
        }).when(comunaService).buscar(any());

        mockMvc.perform(post("/api/v1/boletas").contentType(MediaType.APPLICATION_JSON)
                        .content(COMPRA.formatted("GPU-RTX4060", 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje")
                        .value("No se pudo guardar: los datos chocan con otro registro. Intenta de nuevo."));

        // El intento inicial mas los 5 reintentos.
        verify(comunaService, times(6)).buscar(any());
        assertThat(stockDe("GPU-RTX4060")).isEqualTo(stockAntes);
        assertThat(numeroDeBoletas()).isEqualTo(boletasAntes);
    }

    @Test
    void unaRespuestaDefinitivaComoSinStockNoSeReintenta() throws Exception {
        int stockAntes = stockDe("PER-KB-MECH");

        mockMvc.perform(post("/api/v1/boletas").contentType(MediaType.APPLICATION_JSON)
                        .content(COMPRA.formatted("PER-KB-MECH", stockAntes + 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("Sin stock suficiente: Teclado mecanico Redragon Kumara K552 (quedan " + stockAntes + ")."));

        verify(comunaService, times(1)).buscar(any());
        assertThat(stockDe("PER-KB-MECH")).isEqualTo(stockAntes);
    }
}
