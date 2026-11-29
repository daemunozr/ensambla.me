package cl.duoc.ensamblame.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import cl.duoc.ensamblame.dto.response.ComunaResponse;
import cl.duoc.ensamblame.exception.RecursoNoEncontradoException;
import cl.duoc.ensamblame.model.Comuna;
import cl.duoc.ensamblame.repository.ComunaRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ComunaServiceTest {

    @Mock
    private ComunaRepository comunaRepository;

    private ComunaService servicio;

    @BeforeEach
    void preparar() {
        servicio = new ComunaService(comunaRepository);
    }

    @Test
    void listarDevuelveCodigoYNombreEnElOrdenDelRepositorio() {
        when(comunaRepository.findAllByOrderByNombreAsc())
                .thenReturn(List.of(new Comuna("nunoa", "Nunoa"), new Comuna("vina-del-mar", "Vina del Mar")));

        List<ComunaResponse> comunas = servicio.listar();

        assertEquals(List.of(new ComunaResponse("nunoa", "Nunoa"), new ComunaResponse("vina-del-mar", "Vina del Mar")),
                comunas);
    }

    @Test
    void laRespuestaSoloTieneCodigoYNombre() {
        // No hay region: del despacho se encarga una empresa de logistica que ya conoce la geografia.
        assertEquals(List.of("codigo", "nombre"),
                java.util.Arrays.stream(ComunaResponse.class.getRecordComponents()).map(c -> c.getName()).toList());
    }

    @Test
    void buscarUnaComunaExistenteLaDevuelve() {
        Comuna nunoa = new Comuna("nunoa", "Nunoa");
        when(comunaRepository.findById("nunoa")).thenReturn(Optional.of(nunoa));

        assertSame(nunoa, servicio.buscar("nunoa"));
    }

    @Test
    void buscarUnaComunaInexistenteLanzaNoEncontradoConElCodigoEnElMensaje() {
        when(comunaRepository.findById("xx")).thenReturn(Optional.empty());

        RecursoNoEncontradoException error = assertThrows(RecursoNoEncontradoException.class,
                () -> servicio.buscar("xx"));

        assertEquals("No existe la comuna xx.", error.getMessage());
    }
}
