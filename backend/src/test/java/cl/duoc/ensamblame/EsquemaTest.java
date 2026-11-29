package cl.duoc.ensamblame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

/**
 * Comprueba el esquema que Hibernate crea de verdad (la aplicacion completa con H2 en memoria), no las
 * anotaciones: la API valida primero, pero la base es la segunda linea de defensa, y una escritura directa o
 * un defecto de la validacion no debe poder guardar un stock negativo ni una cantidad de -2 (el desbordamiento
 * de las lineas repetidas lo hizo). Las escrituras van directo por JDBC, sin pasar por ningun servicio.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:esquema;MODE=MariaDB;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secreto=secreto-de-prueba-con-mas-de-treinta-y-dos-caracteres"})
class EsquemaTest {

    private final JdbcTemplate jdbc;

    @Autowired
    EsquemaTest(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    private Integer largoDe(String tabla, String columna) {
        return jdbc.queryForObject("""
                select character_maximum_length from information_schema.columns
                where upper(table_name) = upper(?) and upper(column_name) = upper(?)""",
                Integer.class, tabla, columna);
    }

    @Test
    void lasColumnasDeLasClavesForaneasMidenLoMismoQueLasClavesQueReferencian() {
        // @MapsId ignoraba el length del id compuesto y las dejaba en varchar(255).
        assertThat(largoDe("detalles_boleta", "boleta_numero")).isEqualTo(largoDe("boletas", "numero")).isEqualTo(14);
        assertThat(largoDe("detalles_boleta", "producto_sku")).isEqualTo(largoDe("productos", "sku")).isEqualTo(50);
    }

    @Test
    void laSesionApuntaAUnaCuentaConLaMismaMedidaYSeBorraConEllaEnCascada() {
        assertThat(largoDe("sesiones", "usuario_run")).isEqualTo(largoDe("usuarios", "run")).isEqualTo(9);
        jdbc.update("""
                insert into usuarios (run, nombre, apellidos, correo, contrasena, comuna_codigo, direccion, tipo_usuario)
                values ('222222222', 'Eva', 'Rios Paz', 'eva@gmail.com', 'x', 'nunoa', 'Calle 1', 'CLIENTE')""");
        jdbc.update("insert into sesiones (id, usuario_run, jti_actual, expira_en) values ('s-1', '222222222', 'j-1', now())");

        // Una cuenta con sesiones activas se puede eliminar: la base borra las sesiones, no las deja huerfanas.
        jdbc.update("delete from usuarios where run = '222222222'");

        assertThat(jdbc.queryForObject("select count(*) from sesiones where id = 's-1'", Integer.class)).isZero();
    }

    @Test
    void unaSesionNoPuedeApuntarAUnaCuentaQueNoExiste() {
        assertThatThrownBy(() -> jdbc.update(
                "insert into sesiones (id, usuario_run, jti_actual, expira_en) values ('s-2', '999999999', 'j-2', now())"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    static Stream<Arguments> escriturasQueLaBaseDebeRechazar() {
        String producto = " where sku = 'CPU-R5-7600'";
        String detalle = " where boleta_numero = 'ORD-2026-0001' and producto_sku = 'CPU-R5-7600'";
        return Stream.of(
                Arguments.of("update productos set stock = -1" + producto, "ck_productos_stock"),
                Arguments.of("update productos set stock_critico = -1" + producto, "ck_productos_stock_critico"),
                Arguments.of("update productos set precio = -1" + producto, "ck_productos_precio"),
                Arguments.of("update productos set descuento = 91" + producto, "ck_productos_descuento"),
                Arguments.of("update productos set descuento = -1" + producto, "ck_productos_descuento"),
                Arguments.of("update detalles_boleta set cantidad = 0" + detalle, "ck_detalles_boleta_cantidad"),
                Arguments.of("update detalles_boleta set cantidad = -2" + detalle, "ck_detalles_boleta_cantidad"),
                Arguments.of("update detalles_boleta set precio_unitario = -1" + detalle,
                        "ck_detalles_boleta_precio_unitario"),
                Arguments.of("update boletas set costo_envio = -1 where numero = 'ORD-2026-0001'",
                        "ck_boletas_costo_envio"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("escriturasQueLaBaseDebeRechazar")
    void laBaseRechazaUnValorFueraDeRangoYNombraLaRestriccion(String sentencia, String restriccion) {
        assertThatThrownBy(() -> jdbc.update(sentencia))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(restriccion.toUpperCase());
    }

    @Test
    void losValoresDeBordeSiSeAceptan() {
        // Que las restricciones no sean mas estrictas que la API: 0 unidades, 90 % y los opcionales en null.
        String producto = " where sku = 'PSU-650-BRONZE'";

        assertThat(jdbc.update("update productos set stock = 0, precio = 0, stock_critico = 0, descuento = 90" + producto))
                .isEqualTo(1);
        assertThat(jdbc.update("update productos set stock_critico = null, descuento = null" + producto)).isEqualTo(1);
        assertThat(jdbc.update("update productos set descuento = 0" + producto)).isEqualTo(1);
        assertThat(jdbc.update("update boletas set costo_envio = 0 where numero = 'ORD-2026-0001'")).isEqualTo(1);
        assertThat(jdbc.update("""
                update detalles_boleta set cantidad = 1, precio_unitario = 0
                where boleta_numero = 'ORD-2026-0001' and producto_sku = 'RAM-DDR5-32-6000'""")).isEqualTo(1);
    }
}
