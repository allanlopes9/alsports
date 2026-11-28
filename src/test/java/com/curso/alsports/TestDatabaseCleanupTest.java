package com.curso.alsports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.Closeable;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class TestDatabaseCleanupTest {

    @Test
    void repeteAoReceberSqlState55006() throws SQLException {
        List<Long> esperas = new ArrayList<>();
        int[] chamadas = {0};
        TestDatabaseCleanup.ComandoSql comando = () -> {
            if (++chamadas[0] < 3) {
                throw bancoEmUso();
            }
        };

        TestDatabaseCleanup.executarComRetry(comando, esperas::add);

        assertThat(chamadas[0]).isEqualTo(3);
        assertThat(esperas).containsExactly(100L, 100L);
    }

    @Test
    void naoRepeteOutroSqlState() {
        List<Long> esperas = new ArrayList<>();
        int[] chamadas = {0};
        TestDatabaseCleanup.ComandoSql comando = () -> {
            chamadas[0]++;
            throw new SQLException("falha de sintaxe", "42601");
        };

        assertThatThrownBy(() -> TestDatabaseCleanup.executarComRetry(
                comando, esperas::add))
                .isInstanceOfSatisfying(SQLException.class,
                        ex -> assertThat(ex.getSQLState()).isEqualTo("42601"));
        assertThat(chamadas[0]).isEqualTo(1);
        assertThat(esperas).isEmpty();
    }

    @Test
    void desisteAposVinteTentativas() {
        List<Long> esperas = new ArrayList<>();
        int[] chamadas = {0};
        TestDatabaseCleanup.ComandoSql comando = () -> {
            chamadas[0]++;
            throw bancoEmUso();
        };

        assertThatThrownBy(() -> TestDatabaseCleanup.executarComRetry(
                comando, esperas::add))
                .isInstanceOf(SQLException.class);
        assertThat(chamadas[0]).isEqualTo(20);
        assertThat(esperas).hasSize(19);
    }

    @Test
    void interrupcaoPropagaFalhaOriginalEMarcaThread() {
        TestDatabaseCleanup.ComandoSql comando = () -> {
            throw bancoEmUso();
        };
        TestDatabaseCleanup.Espera espera = milissegundos -> {
            throw new InterruptedException("interrompida");
        };

        try {
            assertThatThrownBy(() -> TestDatabaseCleanup.executarComRetry(
                    comando, espera))
                    .isInstanceOfSatisfying(SQLException.class,
                            ex -> assertThat(ex.getSQLState()).isEqualTo("55006"));
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void tentarFecharRetornaFalhaSemLancar() throws IOException {
        IOException falha = new IOException("falha ao fechar");
        Closeable closeable = () -> {
            throw falha;
        };

        assertThat(TestDatabaseCleanup.tentarFechar(closeable)).isSameAs(falha);
    }

    @Test
    void tentarFecharRetornaNuloQuandoNaoHaRecurso() {
        assertThat(TestDatabaseCleanup.tentarFechar(null)).isNull();
    }

    @Test
    void lancarSeFalhouLancaComCausa() {
        IOException falha = new IOException("falha ao fechar");

        assertThatThrownBy(() -> TestDatabaseCleanup.lancarSeFalhou(falha))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Falha ao fechar o pool de testes")
                .hasCause(falha);
    }

    @Test
    void lancarSeFalhouNaoFazNadaSemFalha() {
        TestDatabaseCleanup.lancarSeFalhou(null);
    }

    private static SQLException bancoEmUso() {
        return new SQLException("database em uso", "55006");
    }
}
