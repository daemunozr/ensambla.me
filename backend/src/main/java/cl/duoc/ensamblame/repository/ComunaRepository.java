package cl.duoc.ensamblame.repository;

import cl.duoc.ensamblame.model.Comuna;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComunaRepository extends JpaRepository<Comuna, String> {

    // Por nombre, que es como las ve quien elige una en un formulario.
    List<Comuna> findAllByOrderByNombreAsc();
}
