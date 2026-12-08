package sound.pezao.backend.desktop;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * "StockFlow.exe --desinstalar": chamado pelo desinstalador (desktop/instalador/main.wxs) antes de remover os
 * arquivos, para perguntar se os dados vão junto. Não roda em atualização nem em desinstalação silenciosa.
 */
final class Desinstalacao {

    static final String ARGUMENTO = "--desinstalar";

    private Desinstalacao() {
    }

    static void perguntarSeApagaDados() {
        Path pasta = StockFlowDesktop.PASTA;
        if (!Files.isDirectory(pasta)) {
            return;
        }
        String[] opcoes = {"Manter os dados", "Apagar os dados"};
        JOptionPane pane = new JOptionPane("O que fazer com os dados do StockFlow?\n\n"
                + "Banco de dados, imagens, configuração de e-mail e logs em:\n" + pasta + "\n\n"
                + "Manter: instalando de novo na mesma pasta, tudo volta.\n"
                + "Apagar: remove tudo, sem como recuperar.",
                JOptionPane.WARNING_MESSAGE, JOptionPane.DEFAULT_OPTION, null, opcoes, opcoes[0]);
        JDialog dialogo = pane.createDialog("Desinstalar o StockFlow");
        dialogo.setAlwaysOnTop(true); // sem isso abre atrás da janela do desinstalador
        dialogo.setVisible(true);
        dialogo.dispose();
        if (!opcoes[1].equals(pane.getValue())) {
            return;
        }

        // O desinstalador já pediu para fechar o StockFlow; se ainda estiver aberto, o banco fica travado.
        ProcessHandle.current().info().command().ifPresent(exe -> ProcessHandle.allProcesses()
                .filter(p -> !p.equals(ProcessHandle.current()) && p.info().command().filter(exe::equals).isPresent())
                .forEach(ProcessHandle::destroy));
        try {
            apagar(pasta);
        } catch (IOException e) {
            ConfiguracaoEmail.avisar("Não foi possível apagar todos os dados (" + e.getMessage()
                    + ").\nApague manualmente a pasta:\n" + pasta, JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Apaga a pasta com tudo dentro, dos arquivos para as pastas. */
    static void apagar(Path pasta) throws IOException {
        try (Stream<Path> caminhos = Files.walk(pasta)) {
            for (Path caminho : caminhos.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(caminho);
            }
        }
    }
}
