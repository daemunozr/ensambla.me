package cl.duoc.ensamblame.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * Activa @Retryable, que Spring Boot no habilita solo. Su orden por defecto (LOWEST_PRECEDENCE - 1)
 * es anterior al de @Transactional, de modo que el reintento envuelve a la transaccion: cada
 * intento es una transaccion nueva, con su propia instantanea de la base.
 */
@Configuration
@EnableResilientMethods
public class ResilienciaConfig {
}
