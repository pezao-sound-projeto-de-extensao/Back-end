package sound.pezao.backend.desktop;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import sound.pezao.backend.BackendApplication;

import javax.jmdns.JmDNS;
import javax.swing.JOptionPane;
import java.awt.Desktop;
import java.awt.Image;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.Toolkit;
import java.awt.TrayIcon;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/** Entrada do executável Windows: sobe o backend com o front embutido e fica na bandeja do sistema. */
public final class StockFlowDesktop {

    // Instalado: <pasta escolhida no instalador>\dados, a mesma para todos os usuários do Windows
    // (o StockFlow.cfg passa -Dstockflow.pasta=$ROOTDIR/dados). Rodando o jar direto: %USERPROFILE%\stockflow.
    static final Path PASTA = Path.of(System.getProperty("stockflow.pasta",
            System.getProperty("user.home") + "/stockflow"));

    private static final Logger log = LoggerFactory.getLogger(StockFlowDesktop.class);
    // 8081 e não 8080, a porta padrão de muito programa. Trocável com -Dserver.port no StockFlow.cfg.
    private static final int PORTA = Integer.getInteger("server.port", 8081);
    private static final String ENDERECO = "http://localhost:" + PORTA;
    // Nome na rede local: Windows 10/11, iPhone, Mac e Android recente resolvem .local por mDNS.
    static final String NOME_NA_REDE = "stockflow";

    // Edge vem em todo Windows 10/11; --app abre só a página, sem abas nem barra de endereço.
    private static final List<String[]> NAVEGADORES = List.of(
            new String[]{"ProgramFiles(x86)", "Microsoft\\Edge\\Application\\msedge.exe"},
            new String[]{"ProgramFiles", "Microsoft\\Edge\\Application\\msedge.exe"},
            new String[]{"ProgramFiles", "Google\\Chrome\\Application\\chrome.exe"},
            new String[]{"ProgramFiles(x86)", "Google\\Chrome\\Application\\chrome.exe"},
            new String[]{"LOCALAPPDATA", "Google\\Chrome\\Application\\chrome.exe"});

    private static String[] argumentos;
    private static volatile ConfigurableApplicationContext contexto;
    private static TrayIcon icone;
    private static boolean navegadorAberto;
    private static final List<JmDNS> anuncios = new CopyOnWriteArrayList<>();

    private StockFlowDesktop() {
    }

    public static void main(String[] args) throws IOException {
        if (List.of(args).contains(Desinstalacao.ARGUMENTO)) {
            Desinstalacao.perguntarSeApagaDados();
            return;
        }

        // Antes do Spring Data JPA: o SQLite cria o dados.db, mas não a pasta.
        Files.createDirectories(PASTA);

        // Clicou no executável com o sistema já aberto: só mostra a tela.
        if (jaEstaRodando()) {
            abrirNavegador();
            return;
        }

        // Segredo novo a cada início: o access token dura 5 min e o refresh token fica no banco,
        // então a sessão continua; e nenhum segredo fixo vai junto com o executável.
        if (System.getProperty("jwt.secret") == null) {
            byte[] bytes = new byte[48];
            new SecureRandom().nextBytes(bytes);
            System.setProperty("jwt.secret", Base64.getEncoder().encodeToString(bytes));
        }

        argumentos = args;
        System.setProperty("server.port", String.valueOf(PORTA)); // o Spring sobe na mesma porta
        System.setProperty("java.awt.headless", "false");
        criarIconeNaBandeja();
        anunciarNaRede();
        iniciar();
    }

    private static void iniciar() {
        SpringApplication app = new SpringApplication(BackendApplication.class);
        app.setHeadless(false); // o Spring Boot liga o modo headless por padrão, e aí não há bandeja nem janelas
        app.setAdditionalProfiles("cliente", "desktop");
        app.addListeners((ApplicationListener<ApplicationReadyEvent>) evento -> aoFicarPronto());
        try {
            contexto = app.run(argumentos);
        } catch (RuntimeException e) {
            log.error("Falha ao iniciar o StockFlow.", e);
            JOptionPane.showMessageDialog(null, "Não foi possível iniciar o StockFlow.\nDetalhes em "
                    + PASTA.resolve("logs") + "\n\n" + e.getMessage(), "StockFlow", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }

    private static void aoFicarPronto() {
        if (icone != null) {
            icone.setToolTip("StockFlow - " + ENDERECO);
        }
        if (!navegadorAberto) {
            navegadorAberto = true;
            abrirNavegador();
        }
        if (icone != null && !ConfiguracaoEmail.configurado()) {
            icone.displayMessage("StockFlow", "Configure o e-mail remetente (recuperação de senha) "
                    + "clicando com o botão direito neste ícone.", TrayIcon.MessageType.INFO);
        }
    }

    /** Fecha o contexto e sobe de novo no mesmo processo, para ler o email.properties novo. */
    private static void reiniciar() {
        new Thread(() -> {
            if (icone != null) {
                icone.setToolTip("StockFlow - reiniciando...");
            }
            if (contexto != null) {
                contexto.close();
            }
            iniciar();
        }, "stockflow-reinicio").start();
    }

    private static void sair() {
        int codigo = contexto != null ? SpringApplication.exit(contexto) : 0;
        anuncios.forEach(StockFlowDesktop::fechar);
        if (icone != null) {
            SystemTray.getSystemTray().remove(icone);
        }
        System.exit(codigo);
    }

    // ponytail: sem bandeja (alguns Linux) não há "Sair" na tela; no Windows ela sempre existe
    private static void criarIconeNaBandeja() {
        if (!SystemTray.isSupported()) {
            log.warn("Bandeja do sistema indisponível: encerre o StockFlow pelo gerenciador de tarefas.");
            return;
        }
        PopupMenu menu = new PopupMenu();
        adicionar(menu, "Abrir StockFlow", StockFlowDesktop::abrirNavegador);
        adicionar(menu, "Acessar pelo celular...", StockFlowDesktop::mostrarEnderecoNaRede);
        adicionar(menu, "Configurar e-mail...", () -> ConfiguracaoEmail.editar(StockFlowDesktop::reiniciar));
        menu.addSeparator();
        adicionar(menu, "Sair", StockFlowDesktop::sair);

        // Logo do site (Front-end src/assets/logo.png) recortado até o círculo, para não sumir em 16 px.
        Image logo = Toolkit.getDefaultToolkit().getImage(StockFlowDesktop.class.getResource("/desktop/icone.png"));
        icone = new TrayIcon(logo, "StockFlow - iniciando...", menu);
        icone.setImageAutoSize(true);
        icone.addActionListener(e -> abrirNavegador()); // duplo clique
        try {
            SystemTray.getSystemTray().add(icone);
        } catch (Exception e) {
            log.warn("Não foi possível criar o ícone na bandeja.", e);
            icone = null;
        }
    }

    private static void adicionar(PopupMenu menu, String texto, Runnable acao) {
        MenuItem item = new MenuItem(texto);
        item.addActionListener(e -> acao.run());
        menu.add(item);
    }

    static void abrirNavegador() {
        for (String[] navegador : NAVEGADORES) {
            String base = System.getenv(navegador[0]);
            if (base != null && Files.isRegularFile(Path.of(base, navegador[1]))) {
                try {
                    new ProcessBuilder(Path.of(base, navegador[1]).toString(), "--app=" + ENDERECO).start();
                    return;
                } catch (IOException e) {
                    log.warn("Falha ao abrir {}.", navegador[1], e);
                }
            }
        }
        try {
            Desktop.getDesktop().browse(URI.create(ENDERECO));
        } catch (Exception e) {
            log.warn("Não foi possível abrir o navegador; acesse {} manualmente.", ENDERECO, e);
        }
    }

    /** Responde stockflow.local com o IP de cada placa na rede local. Em segundo plano: o anúncio leva segundos. */
    private static void anunciarNaRede() {
        for (InetAddress ip : ipsNaRede()) {
            Thread.ofVirtual().start(() -> {
                try {
                    anuncios.add(JmDNS.create(ip, NOME_NA_REDE));
                } catch (IOException e) {
                    log.warn("Não foi possível anunciar {}.local em {}.", NOME_NA_REDE, ip, e);
                }
            });
        }
    }

    private static void fechar(JmDNS anuncio) {
        try {
            anuncio.close();
        } catch (IOException e) {
            log.debug("Falha ao encerrar o anúncio na rede.", e);
        }
    }

    private static void mostrarEnderecoNaRede() {
        List<InetAddress> ips = ipsNaRede();
        String alternativas = ips.stream().map(ip -> "http://" + ip.getHostAddress() + ":" + PORTA)
                .collect(Collectors.joining("\n"));
        ConfiguracaoEmail.avisar(ips.isEmpty()
                ? "Este computador não está conectado a nenhuma rede local."
                : "No celular, conectado ao mesmo Wi-Fi deste computador, abra:\n\n"
                        + "http://" + NOME_NA_REDE + ".local:" + PORTA
                        + "\n\nSe não abrir (alguns Android não reconhecem .local), use:\n" + alternativas,
                JOptionPane.INFORMATION_MESSAGE);
    }

    /** IPv4 da rede local (192.168.x.x, 10.x.x.x...) de cada placa ligada: Wi-Fi, cabo. */
    static List<InetAddress> ipsNaRede() {
        try {
            return NetworkInterface.networkInterfaces()
                    .filter(StockFlowDesktop::ligada)
                    .flatMap(NetworkInterface::inetAddresses)
                    .filter(ip -> ip instanceof Inet4Address && ip.isSiteLocalAddress())
                    .toList();
        } catch (SocketException e) {
            log.warn("Não foi possível listar as placas de rede.", e);
            return List.of();
        }
    }

    private static boolean ligada(NetworkInterface placa) {
        try {
            return placa.isUp() && !placa.isLoopback() && !placa.isVirtual();
        } catch (SocketException e) {
            return false;
        }
    }

    private static boolean jaEstaRodando() {
        try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build()) {
            HttpResponse<Void> resposta = http.send(
                    HttpRequest.newBuilder(URI.create(ENDERECO + "/api/health")).timeout(Duration.ofSeconds(2)).build(),
                    HttpResponse.BodyHandlers.discarding());
            return resposta.statusCode() == 200;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
