package cl.duoc.ensamblame.exception;

import java.lang.reflect.Method;
import org.hibernate.exception.SnapshotIsolationException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.resilience.retry.MethodRetryPredicate;

/**
 * Reconoce el choque entre dos transacciones simultaneas, que se resuelve repitiendo la operacion.
 * MariaDB 11.8 aisla por instantanea: si otra transaccion confirma un cambio en una fila que esta
 * ya habia leido, falla con "Record has changed since last read" en vez de esperar. Hibernate lo
 * lanza como SnapshotIsolationException, que Spring no traduce a ConcurrencyFailureException y
 * llega como JpaSystemException. Tambien cuentan los bloqueos e interbloqueos y la clave repetida
 * (dos compras que piden el mismo numero de boleta).
 *
 * Lo usan @Retryable (como predicado) y ResponseEntityHandler (para responder 409 y no 500).
 */
public class ConflictoDeConcurrencia implements MethodRetryPredicate {

    @Override
    public boolean shouldRetry(Method metodo, Throwable error) {
        return esConflicto(error);
    }

    public static boolean esConflicto(Throwable error) {
        for (Throwable causa = error; causa != null; causa = causa.getCause()) {
            if (causa instanceof SnapshotIsolationException
                    || causa instanceof ConcurrencyFailureException
                    || causa instanceof DataIntegrityViolationException) {
                return true;
            }
        }
        return false;
    }
}
