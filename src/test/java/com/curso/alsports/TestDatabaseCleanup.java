package com.curso.alsports;

import java.io.Closeable;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Limpeza compartilhada dos bancos PostgreSQL temporários dos testes.
 *
 * <p>O {@code DROP DATABASE} é repetido quando o PostgreSQL devolve o SQLState
 * 55006 (database em uso), sem exigir o privilégio {@code pg_signal_backend}.
 * A espera é curta e limitada; nenhum valor de credencial é registrado.</p>
 */
final class TestDatabaseCleanup {

    private static final int MAX_TENTATIVAS = 20;
    private static final long ESPERA_MS = 100L;
    private static final String SQLSTATE_EM_USO = "55006";

    @FunctionalInterface
    interface ComandoSql {
        void executar() throws SQLException;
    }

    @FunctionalInterface
    interface Espera {
        void esperar(long milissegundos) throws InterruptedException;
    }

    private TestDatabaseCleanup() {
    }

    static void removerBanco(Connection conexao, String nomeBanco)
            throws SQLException {

        String sql = "drop database if exists " + nomeBanco;
        executarComRetry(() -> executar(conexao, sql));
    }

    static void executarComRetry(ComandoSql comando) throws SQLException {
        executarComRetry(comando, TestDatabaseCleanup::esperar);
    }

    static void executarComRetry(ComandoSql comando, Espera espera)
            throws SQLException {

        for (int tentativa = 0; tentativa < MAX_TENTATIVAS; tentativa++) {
            try {
                comando.executar();
                return;
            } catch (SQLException ex) {
                boolean repetivel = SQLSTATE_EM_USO.equals(ex.getSQLState());
                if (!repetivel || tentativa == MAX_TENTATIVAS - 1) {
                    throw ex;
                }
                try {
                    espera.esperar(ESPERA_MS);
                } catch (InterruptedException interrompida) {
                    Thread.currentThread().interrupt();
                    throw ex;
                }
            }
        }
    }

    /** @return a falha de fechamento, ou {@code null} quando fechou normalmente. */
    static Exception tentarFechar(Closeable recurso) {
        if (recurso == null) {
            return null;
        }
        try {
            recurso.close();
            return null;
        } catch (Exception ex) {
            return ex;
        }
    }

    static void lancarSeFalhou(Exception falha) {
        if (falha != null) {
            throw new IllegalStateException("Falha ao fechar o pool de testes", falha);
        }
    }

    private static void esperar(long milissegundos) throws InterruptedException {
        Thread.sleep(milissegundos);
    }

    private static void executar(Connection conexao, String sql)
            throws SQLException {

        try (Statement st = conexao.createStatement()) {
            st.executeUpdate(sql);
        }
    }
}
