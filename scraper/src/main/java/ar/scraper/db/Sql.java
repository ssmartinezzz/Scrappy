package ar.scraper.db;

import ar.scraper.model.PersistenciaException;

import org.springframework.dao.DataAccessException;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.sql.SQLException;

final class Sql {

    @FunctionalInterface
    interface Consulta<T> {
        T ejecutar() throws SQLException;
    }

    @FunctionalInterface
    interface Accion {
        void ejecutar() throws SQLException;
    }

    private Sql() {}

    static <T> T traducir(Consulta<T> consulta) {
        try {
            return consulta.ejecutar();
        } catch (SQLException | DataAccessException e) {
            throw new PersistenciaException(e);
        }
    }

    static void traducir(Accion accion) {
        try {
            accion.ejecutar();
        } catch (SQLException | DataAccessException e) {
            throw new PersistenciaException(e);
        }
    }

    static void marcarRollback() {
        TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
    }
}
