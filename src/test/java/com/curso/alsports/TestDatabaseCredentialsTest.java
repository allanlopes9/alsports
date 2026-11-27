package com.curso.alsports;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestDatabaseCredentialsTest {

    @TempDir
    Path temporario;

    @Test
    void lerDoEnvRetornaValorDaChaveSolicitada() throws IOException {
        Path arquivo = temporario.resolve(".env");
        Files.writeString(arquivo,
                "DB_DEV_PASSWORD=outroValor\r\nDB_TEST_PASSWORD=valorFalso\r\n",
                StandardCharsets.UTF_8);

        assertThat(TestDatabaseCredentials.lerDoEnv(arquivo, "DB_TEST_PASSWORD"))
                .isEqualTo("valorFalso");
    }

    @Test
    void lerDoEnvRemoveAspasEnvoltórias() throws IOException {
        Path arquivo = temporario.resolve(".env");
        Files.writeString(arquivo, "DB_TEST_PASSWORD=\"valorFalso\"\r\n",
                StandardCharsets.UTF_8);

        assertThat(TestDatabaseCredentials.lerDoEnv(arquivo, "DB_TEST_PASSWORD"))
                .isEqualTo("valorFalso");
    }

    @Test
    void lerDoEnvRetornaNuloQuandoArquivoNaoExiste() {
        Path arquivo = temporario.resolve("inexistente.env");

        assertThat(TestDatabaseCredentials.lerDoEnv(arquivo, "DB_TEST_PASSWORD"))
                .isNull();
    }

    @Test
    void lerDoEnvRetornaNuloQuandoChaveEstaVazia() throws IOException {
        Path arquivo = temporario.resolve(".env");
        Files.writeString(arquivo, "DB_TEST_PASSWORD=\r\n", StandardCharsets.UTF_8);

        assertThat(TestDatabaseCredentials.lerDoEnv(arquivo, "DB_TEST_PASSWORD"))
                .isNull();
    }
}
