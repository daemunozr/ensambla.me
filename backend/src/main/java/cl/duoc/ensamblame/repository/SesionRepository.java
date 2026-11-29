package cl.duoc.ensamblame.repository;

import cl.duoc.ensamblame.model.Sesion;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface SesionRepository extends JpaRepository<Sesion, String> {

    /**
     * Cambia el token de renovacion vigente de la sesion solo si el que se presenta sigue siendo el vigente y la
     * sesion no vencio. Es una sola sentencia condicional y la base la ejecuta de a una por fila: si dos
     * peticiones traen el mismo token, a una le devuelve 1 y a la otra 0. Devuelve las filas cambiadas.
     */
    @Modifying
    @Query("""
            update Sesion s set s.jtiActual = :nuevo, s.expiraEn = :expiraEn
            where s.id = :id and s.jtiActual = :actual and s.expiraEn > :ahora""")
    int rotar(@Param("id") String id, @Param("actual") String actual, @Param("nuevo") String nuevo,
            @Param("expiraEn") Instant expiraEn, @Param("ahora") Instant ahora);

    /** Borra la sesion si existe (no falla si ya no esta). Devuelve las filas borradas. */
    @Modifying
    @Query("delete from Sesion s where s.id = :id")
    int cerrar(@Param("id") String id);

    /** Limpieza de las sesiones vencidas (LimpiezaDeSesiones); el indice por expira_en evita recorrer toda la tabla. */
    @Modifying
    @Transactional
    @Query("delete from Sesion s where s.expiraEn <= :ahora")
    int purgarVencidas(@Param("ahora") Instant ahora);
}
