package com.itmo.lab2.exception;

import java.sql.SQLException;

/**
 * Вспомогательный класс для распознавания конфликтов параллельных транзакций
 * в цепочке причин исключения. Spring + EclipseLink не всегда превращают
 * код 40001 (serialization_failure) в CannotSerializeTransactionException,
 * поэтому разбираем цепочку причин вручную.
 */
public final class ConcurrencyFailures {

    private ConcurrencyFailures() {}

    public static boolean isConflict(Throwable ex) {
        int depth = 0;
        for (Throwable t = ex; t != null && depth < 15; t = t.getCause(), depth++) {
            if (t instanceof ConflictException
                    || t instanceof org.springframework.dao.OptimisticLockingFailureException
                    || t instanceof org.springframework.dao.CannotAcquireLockException
                    || t instanceof jakarta.persistence.OptimisticLockException
                    || t instanceof org.eclipse.persistence.exceptions.OptimisticLockException) {
                return true;
            }
            if (t instanceof SQLException sql) {
                for (var e = sql; e != null; e = e.getNextException()) {
                    // 40001 = serialization_failure, 40P01 = deadlock_detected
                    if ("40001".equals(e.getSQLState()) || "40P01".equals(e.getSQLState())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
