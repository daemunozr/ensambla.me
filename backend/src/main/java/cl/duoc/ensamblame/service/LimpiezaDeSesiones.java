package cl.duoc.ensamblame.service;

import cl.duoc.ensamblame.repository.SesionRepository;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Borra las sesiones vencidas para que la tabla no crezca sin limite. Una sesion vencida ya no sirve aunque
 * siga en la tabla (la renovacion comprueba la fecha), asi que esto es solo orden. Se hace aparte y no en el
 * login: dos logins simultaneos intentarian borrar las mismas filas y MariaDB hace fallar a uno con "Record
 * has changed since last read".
 */
@Component
public class LimpiezaDeSesiones {

    private static final Logger log = LoggerFactory.getLogger(LimpiezaDeSesiones.class);

    private final SesionRepository sesionRepository;

    public LimpiezaDeSesiones(SesionRepository sesionRepository) {
        this.sesionRepository = sesionRepository;
    }

    @Scheduled(initialDelay = 10, fixedDelay = 60, timeUnit = TimeUnit.MINUTES)
    public void purgarVencidas() {
        try {
            int borradas = sesionRepository.purgarVencidas(Instant.now());
            if (borradas > 0) {
                log.info("Se borraron {} sesiones vencidas.", borradas);
            }
        } catch (RuntimeException e) {
            // Chocar con otra transaccion no es grave: las filas se borran en la proxima vuelta.
            log.warn("No se pudieron borrar las sesiones vencidas: {}", e.getMessage());
        }
    }
}
