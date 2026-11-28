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
 * valores em logs nem em arquivos versionados. A leitura aceita BOM, espaço
 * inicial e o prefixo {@code export}.</p>
 */
final class TestDatabaseCredentials {

    private static final String USUARIO_PADRAO = "alsports_app";
    private static final String URL_PADRAO =
            "jdbc:postgresql://localhost:5432/alsports_test";

    private TestDatabaseCredentials() {
    }

    static String senhaTeste() {
        return resolver("DB_TEST_PASSWORD", null);
    }

    static String usuarioTeste() {
        return resolver("DB_TEST_USERNAME", USUARIO_PADRAO);
    }

    static String urlTeste() {
        return resolver("DB_TEST_URL", URL_PADRAO);
    }

    static String resolver(String chave, String padrao) {
        return resolver(chave, padrao, System.getenv(chave), Path.of(".env"));
    }

    static String resolver(
            String chave, String padrao, String valorAmbiente, Path arquivo) {

        String valor = valorAmbiente;
        if (valor == null || valor.isBlank()) {
            valor = lerDoEnv(arquivo, chave);
        }
        if (valor == null || valor.isBlank()) {
            return padrao;
        }
        return valor;
    }

    static String lerDoEnv(Path arquivo, String chave) {
        if (!Files.isRegularFile(arquivo)) {
            return null;
        }
        String prefixo = chave + "=";
        try (Stream<String> linhas = Files.lines(arquivo, StandardCharsets.UTF_8)) {
            return linhas.map(TestDatabaseCredentials::normalizar)
                    .filter(linha -> linha.startsWith(prefixo))
                    .map(linha -> linha.substring(prefixo.length()).trim())
                    .map(TestDatabaseCredentials::removerAspas)
                    .filter(valor -> !valor.isEmpty())
                    .findFirst()
                    .orElse(null);
        } catch (IOException ex) {
            throw new UncheckedIOException("Falha ao ler " + arquivo, ex);
        }
    }

    private static String normalizar(String linha) {
        String valor = linha.trim();
        if (valor.startsWith("\uFEFF")) {
            valor = valor.substring(1).trim();
        }
        if (valor.startsWith("export ")) {
            valor = valor.substring("export ".length()).trim();
        }
        return valor;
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
