package cl.duoc.ensamblame.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.duoc.ensamblame.repository.SesionRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.CannotAcquireLockException;

@ExtendWith(MockitoExtension.class)
class LimpiezaDeSesionesTest {

    @Mock
    private SesionRepository sesionRepository;

    @InjectMocks
    private LimpiezaDeSesiones limpieza;

    @Test
    void borraLasSesionesQueVencieronAntesDeAhora() {
        Instant antes = Instant.now();

        limpieza.purgarVencidas();

        ArgumentCaptor<Instant> corte = ArgumentCaptor.forClass(Instant.class);
        verify(sesionRepository).purgarVencidas(corte.capture());
        assertFalse(corte.getValue().isBefore(antes));
    }

    @Test
    void siChocaConOtraTransaccionNoLanzaNada() {
        // Una tarea programada que lanza una excepcion no debe tumbar nada: se reintenta en la proxima vuelta.
        when(sesionRepository.purgarVencidas(any())).thenThrow(new CannotAcquireLockException("bloqueo"));

        assertDoesNotThrow(() -> limpieza.purgarVencidas());
    }
}
