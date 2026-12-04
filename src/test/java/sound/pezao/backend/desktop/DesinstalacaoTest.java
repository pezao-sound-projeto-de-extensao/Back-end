package sound.pezao.backend.desktop;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Testes para Desinstalacao")
class DesinstalacaoTest {

    @Test
    @DisplayName("Deve apagar a pasta de dados com subpastas e arquivos, sem tocar na pasta de cima")
    void deveApagarPastaComTudoDentro(@TempDir Path instalacao) throws Exception {
        Path dados = instalacao.resolve("dados");
        Files.createDirectories(dados.resolve("arquivos/images/full"));
        Files.writeString(dados.resolve("dados.db"), "banco");
        Files.writeString(dados.resolve("arquivos/images/full/abc.webp"), "foto");

        Desinstalacao.apagar(dados);

        assertFalse(Files.exists(dados));
        assertTrue(Files.isDirectory(instalacao));
    }
}
