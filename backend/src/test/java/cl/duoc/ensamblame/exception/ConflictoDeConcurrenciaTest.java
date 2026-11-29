package cl.duoc.ensamblame.exception;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import org.hibernate.exception.SnapshotIsolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.jpa.JpaSystemException;

class ConflictoDeConcurrenciaTest {

    private static SnapshotIsolationException choqueDeMariaDb() {
        return new SnapshotIsolationException("could not execute statement",
                new SQLException("Record has changed since last read in table 'boletas'; try restarting transaction"),
                "insert into boletas");
    }

    @Test
    void elChoqueDeInstantaneaDeMariaDbEsUnConflictoAunqueSpringLoDejeEnJpaSystemException() {
        assertTrue(ConflictoDeConcurrencia.esConflicto(new JpaSystemException(choqueDeMariaDb())));
    }

    @Test
    void unBloqueoOUnaClaveRepetidaTambienSonConflictos() {
        assertTrue(ConflictoDeConcurrencia.esConflicto(new CannotAcquireLockException("deadlock")));
        assertTrue(ConflictoDeConcurrencia.esConflicto(new DataIntegrityViolationException("Duplicate entry")));
    }

    @Test
    void seBuscaEnTodaLaCadenaDeCausas() {
        assertTrue(ConflictoDeConcurrencia.esConflicto(
                new IllegalStateException("envoltorio", new RuntimeException("otro", choqueDeMariaDb()))));
    }

    @Test
    void lasRespuestasDefinitivasYLosErroresComunesNoSeReintentan() {
        assertFalse(ConflictoDeConcurrencia.esConflicto(new ReglaNegocioException("Sin stock suficiente: X (sin stock).")));
        assertFalse(ConflictoDeConcurrencia.esConflicto(new RecursoNoEncontradoException("No existe el producto X.")));
        assertFalse(ConflictoDeConcurrencia.esConflicto(new SolicitudInvalidaException("Cantidad demasiado grande.")));
        assertFalse(ConflictoDeConcurrencia.esConflicto(new IllegalStateException("otro error")));
        assertFalse(ConflictoDeConcurrencia.esConflicto(new JpaSystemException(new RuntimeException("otra causa"))));
    }

    @Test
    void comoPredicadoDeRetryableDecideConLaMismaRegla() throws NoSuchMethodException {
        ConflictoDeConcurrencia predicado = new ConflictoDeConcurrencia();
        java.lang.reflect.Method metodo = Object.class.getMethod("toString");

        assertTrue(predicado.shouldRetry(metodo, new JpaSystemException(choqueDeMariaDb())));
        assertFalse(predicado.shouldRetry(metodo, new ReglaNegocioException("Sin stock.")));
    }
}
