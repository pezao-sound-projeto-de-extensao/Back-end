package sound.pezao.backend.desktop;

import org.springframework.mail.javamail.JavaMailSenderImpl;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Credenciais do e-mail remetente (recuperação de senha). Ficam em email.properties, que o
 * application-desktop.properties importa com spring.config.import: as chaves são as próprias do Spring.
 */
final class ConfiguracaoEmail {

    static final Path ARQUIVO = StockFlowDesktop.PASTA.resolve("email.properties");

    private ConfiguracaoEmail() {
    }

    static boolean configurado() {
        return Files.exists(ARQUIVO);
    }

    /** Abre a janela; ao salvar, chama aoSalvar (o StockFlow reinicia para usar as credenciais novas). */
    static void editar(Runnable aoSalvar) {
        SwingUtilities.invokeLater(() -> {
            Properties atual = ler(ARQUIVO);
            JTextField host = new JTextField(atual.getProperty("spring.mail.host", "smtp.gmail.com"));
            JTextField porta = new JTextField(atual.getProperty("spring.mail.port", "587"));
            JTextField usuario = new JTextField(atual.getProperty("spring.mail.username", ""));
            JPasswordField senha = new JPasswordField(atual.getProperty("spring.mail.password", ""));
            JTextField remetente = new JTextField(atual.getProperty("app.email.remetente", ""));
            Object[] campos = {
                    "Servidor SMTP (Gmail: smtp.gmail.com, Outlook: smtp.office365.com)", host,
                    "Porta (587 = STARTTLS, 465 = SSL)", porta,
                    "Usuário (e-mail da conta)", usuario,
                    "Senha (no Gmail, uma \"senha de app\")", senha,
                    "Remetente (vazio = o usuário acima)", remetente
            };

            while (true) {
                if (perguntar(campos, "StockFlow - e-mail remetente", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
                    return;
                }
                Properties nova;
                try {
                    nova = montar(host.getText(), porta.getText(), usuario.getText(),
                            new String(senha.getPassword()), remetente.getText());
                } catch (IllegalArgumentException e) {
                    avisar(e.getMessage(), JOptionPane.WARNING_MESSAGE);
                    continue;
                }

                String falha = testarConexao(nova);
                if (falha != null && perguntar("Não foi possível entrar no servidor de e-mail:\n" + falha
                        + "\n\nSalvar mesmo assim?", "StockFlow", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                    continue;
                }

                salvar(nova, ARQUIVO);
                avisar("E-mail salvo. O StockFlow vai reiniciar para usar as novas credenciais.",
                        JOptionPane.INFORMATION_MESSAGE);
                aoSalvar.run();
                return;
            }
        });
    }

    static Properties montar(String host, String porta, String usuario, String senha, String remetente) {
        host = host.trim();
        usuario = usuario.trim();
        remetente = remetente.trim();
        if (host.isEmpty() || usuario.isEmpty() || senha.isEmpty()) {
            throw new IllegalArgumentException("Preencha servidor, usuário e senha.");
        }
        int numeroPorta;
        try {
            numeroPorta = Integer.parseInt(porta.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Porta inválida: " + porta);
        }
        boolean ssl = numeroPorta == 465;

        Properties p = new Properties();
        p.setProperty("spring.mail.host", host);
        p.setProperty("spring.mail.port", String.valueOf(numeroPorta));
        p.setProperty("spring.mail.username", usuario);
        p.setProperty("spring.mail.password", senha);
        p.setProperty("spring.mail.properties.mail.smtp.auth", "true");
        p.setProperty("spring.mail.properties.mail.smtp.starttls.enable", String.valueOf(!ssl));
        p.setProperty("spring.mail.properties.mail.smtp.ssl.enable", String.valueOf(ssl));
        p.setProperty("spring.mail.properties.mail.smtp.connectiontimeout", "10000");
        p.setProperty("spring.mail.properties.mail.smtp.timeout", "10000");
        p.setProperty("app.email.remetente", remetente.isEmpty() ? usuario : remetente);
        return p;
    }

    /** null se entrou no servidor; senão, o motivo. */
    private static String testarConexao(Properties p) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(p.getProperty("spring.mail.host"));
        sender.setPort(Integer.parseInt(p.getProperty("spring.mail.port")));
        sender.setUsername(p.getProperty("spring.mail.username"));
        sender.setPassword(p.getProperty("spring.mail.password"));
        String prefixo = "spring.mail.properties.";
        p.stringPropertyNames().stream().filter(k -> k.startsWith(prefixo))
                .forEach(k -> sender.getJavaMailProperties().setProperty(k.substring(prefixo.length()), p.getProperty(k)));
        try {
            sender.testConnection();
            return null;
        } catch (Exception e) {
            return e.getMessage();
        }
    }

    static Properties ler(Path arquivo) {
        Properties p = new Properties();
        if (Files.exists(arquivo)) {
            try (Reader r = Files.newBufferedReader(arquivo)) {
                p.load(r);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return p;
    }

    // ponytail: senha em texto puro na pasta do usuário (só ele lê); cifrar com DPAPI se virar requisito
    static void salvar(Properties p, Path arquivo) {
        try (Writer w = Files.newBufferedWriter(arquivo)) {
            p.store(w, "StockFlow - e-mail remetente (editar pelo icone da bandeja)");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static int perguntar(Object mensagem, String titulo, int opcoes) {
        JOptionPane pane = new JOptionPane(mensagem, JOptionPane.PLAIN_MESSAGE, opcoes);
        JDialog dialogo = pane.createDialog(titulo);
        dialogo.setAlwaysOnTop(true); // sem janela-mãe, sem isso abre atrás do navegador
        dialogo.setVisible(true);
        dialogo.dispose();
        return pane.getValue() instanceof Integer opcao ? opcao : JOptionPane.CLOSED_OPTION;
    }

    private static void avisar(String mensagem, int tipo) {
        JOptionPane pane = new JOptionPane(mensagem, tipo);
        JDialog dialogo = pane.createDialog("StockFlow");
        dialogo.setAlwaysOnTop(true);
        dialogo.setVisible(true);
        dialogo.dispose();
    }
}
