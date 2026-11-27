package com.curso.alsports;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/**
 * Resolve credenciais de teste a partir do processo ou do {@code .env} local.
 *
 * <p>As variáveis de ambiente têm precedência. Quando o processo não as
 * carrega, o arquivo {@code .env} na raiz do projeto é usado, sem registrar
 * valores em logs nem em arquivos versionados.</p>
 */
final class TestDatabaseCredentials {

    private TestDatabaseCredentials() {
    }

    static String senhaTeste() {
        String valor = System.getenv("DB_TEST_PASSWORD");
        if (valor == null || valor.isBlank()) {
            valor = lerDoEnv(Path.of(".env"), "DB_TEST_PASSWORD");
        }
        return valor;
    }

    static String lerDoEnv(Path arquivo, String chave) {
        if (!Files.isRegularFile(arquivo)) {
            return null;
        }
        String prefixo = chave + "=";
        try (Stream<String> linhas = Files.lines(arquivo, StandardCharsets.UTF_8)) {
            return linhas.filter(linha -> linha.startsWith(prefixo))
                    .map(linha -> linha.substring(prefixo.length()).trim())
                    .map(TestDatabaseCredentials::removerAspas)
                    .filter(valor -> !valor.isEmpty())
                    .findFirst()
                    .orElse(null);
        } catch (IOException ex) {
            throw new UncheckedIOException("Falha ao ler " + arquivo, ex);
        }
    }

    private static String removerAspas(String valor) {
        if (valor.length() >= 2
                && ((valor.startsWith("\"") && valor.endsWith("\""))
                    || (valor.startsWith("'") && valor.endsWith("'")))) {
            return valor.substring(1, valor.length() - 1);
        }
        return valor;
    }
}
