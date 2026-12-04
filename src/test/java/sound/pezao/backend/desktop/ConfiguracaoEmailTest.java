package sound.pezao.backend.desktop;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConfiguracaoEmailTest {

    @Test
    void porta587UsaStarttlsERemetentePadraoEOUsuario() {
        Properties p = ConfiguracaoEmail.montar(" smtp.gmail.com ", "587", " loja@gmail.com ", "abcd efgh", "");

        assertEquals("smtp.gmail.com", p.getProperty("spring.mail.host"));
        assertEquals("loja@gmail.com", p.getProperty("spring.mail.username"));
        assertEquals("true", p.getProperty("spring.mail.properties.mail.smtp.starttls.enable"));
        assertEquals("false", p.getProperty("spring.mail.properties.mail.smtp.ssl.enable"));
        assertEquals("loja@gmail.com", p.getProperty("app.email.remetente"));
    }

    @Test
    void porta465UsaSsl() {
        Properties p = ConfiguracaoEmail.montar("smtp.x.com", "465", "u@x.com", "s", "Loja <u@x.com>");

        assertEquals("true", p.getProperty("spring.mail.properties.mail.smtp.ssl.enable"));
        assertEquals("false", p.getProperty("spring.mail.properties.mail.smtp.starttls.enable"));
        assertEquals("Loja <u@x.com>", p.getProperty("app.email.remetente"));
    }

    @Test
    void recusaCamposVaziosEPortaInvalida() {
        assertThrows(IllegalArgumentException.class, () -> ConfiguracaoEmail.montar("", "587", "u", "s", ""));
        assertThrows(IllegalArgumentException.class, () -> ConfiguracaoEmail.montar("h", "abc", "u", "s", ""));
    }

    @Test
    void senhaComCaracteresEspeciaisVoltaIgualDoArquivo(@TempDir Path pasta) {
        Path arquivo = pasta.resolve("email.properties");
        String senha = "p@ss=wo:rd\\#!ção ${x}";

        ConfiguracaoEmail.salvar(ConfiguracaoEmail.montar("h", "587", "u@x.com", senha, ""), arquivo);

        assertEquals(senha, ConfiguracaoEmail.ler(arquivo).getProperty("spring.mail.password"));
    }
}
