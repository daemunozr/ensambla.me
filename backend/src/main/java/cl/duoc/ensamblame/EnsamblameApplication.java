package cl.duoc.ensamblame;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Punto de entrada del backend de Ensambla.me. @EnableScheduling activa la limpieza periodica de sesiones. */
@SpringBootApplication
@EnableScheduling
public class EnsamblameApplication {

    public static void main(String[] args) {
        SpringApplication.run(EnsamblameApplication.class, args);
    }
}
