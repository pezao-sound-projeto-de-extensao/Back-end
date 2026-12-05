package sound.pezao.backend.desktop;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import sound.pezao.backend.entities.Cargo;
import sound.pezao.backend.entities.Categoria;
import sound.pezao.backend.entities.Permissao;
import sound.pezao.backend.entities.Unidade;
import sound.pezao.backend.entities.Usuario;
import sound.pezao.backend.repository.CargoRepository;
import sound.pezao.backend.repository.CategoriaRepository;
import sound.pezao.backend.repository.PermissaoRepository;
import sound.pezao.backend.repository.UnidadeRepository;
import sound.pezao.backend.repository.UsuarioRepository;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Configuration
@Profile("desktop")
public class DesktopConfig implements WebMvcConfigurer {

    // Mesmas permissões do init.sql: não há endpoint para criá-las.
    static final Map<String, String> PERMISSOES = new LinkedHashMap<>();

    static {
        PERMISSOES.put("GERENCIAR_USUARIOS", "Permite gerenciar usuarios do sistema");
        PERMISSOES.put("GERENCIAR_CARGOS", "Permite gerenciar cargos do sistema");
        PERMISSOES.put("CADASTRAR_ITENS", "Permite cadastrar novos itens no estoque");
        PERMISSOES.put("EDITAR_ITENS", "Permite editar itens do estoque");
        PERMISSOES.put("EXCLUIR_ITENS", "Permite excluir ou inativar itens do estoque");
        PERMISSOES.put("REGISTRAR_ENTRADA", "Permite registrar entradas de estoque");
        PERMISSOES.put("REGISTRAR_SAIDA", "Permite registrar saidas de estoque");
        PERMISSOES.put("VER_RELATORIOS", "Permite visualizar relatorios do sistema");
        PERMISSOES.put("GERENCIAR_ORCAMENTOS", "Permite gerenciar clientes e orcamentos");
        PERMISSOES.put("GERENCIAR_ENCOMENDAS", "Permite gerenciar encomendas");
    }

    // O formulário de produto exige unidade e categoria, mas o front não tem tela para criá-las. As do init.sql
    // (acentuadas) e mais as de uma loja de som, alarme e acessórios automotivos.
    static final Map<String, String> UNIDADES = new LinkedHashMap<>();

    static {
        UNIDADES.put("Unidade", "UN");
        UNIDADES.put("Par", "PR");
        UNIDADES.put("Metro", "M");
        UNIDADES.put("Peça", "PC");
        UNIDADES.put("Jogo", "JG");
        UNIDADES.put("Kit", "KIT");
        UNIDADES.put("Conjunto", "CJ");
        UNIDADES.put("Caixa", "CX");
        UNIDADES.put("Pacote", "PCT");
        UNIDADES.put("Rolo", "RL");
        UNIDADES.put("Centímetro", "CM");
        UNIDADES.put("Metro quadrado", "M2");
        UNIDADES.put("Litro", "L");
        UNIDADES.put("Mililitro", "ML");
        UNIDADES.put("Quilograma", "KG");
        UNIDADES.put("Grama", "G");
    }

    static final List<String> CATEGORIAS = List.of(
            "Som Automotivo",
            "Alto-falantes e Woofers",
            "Subwoofers e Caixas Acústicas",
            "Amplificadores e Módulos",
            "Centrais Multimídia e Rádios",
            "Processadores e Crossovers",
            "Tweeters e Drivers",
            "Antenas",
            "Alarmes Automotivos",
            "Travas Elétricas",
            "Vidros Elétricos",
            "Rastreadores e Bloqueadores",
            "Câmeras e Sensores de Estacionamento",
            "Baterias",
            "Cabos e Conectores",
            "Fusíveis e Porta-fusíveis",
            "Chicotes, Molduras e Adaptadores",
            "Iluminação",
            "Lâmpadas e LEDs",
            "Películas e Insulfilm",
            "Materiais de Capa",
            "Acessórios Elétricos",
            "Acessórios Internos",
            "Acessórios Externos",
            "Materiais de Instalação",
            "Outros");

    /** O SecurityConfig exige login em tudo; as telas e arquivos do React (fora de /api) ficam livres. */
    @Bean
    @Order(0)
    SecurityFilterChain telasDoFront(HttpSecurity http) throws Exception {
        return http
                .securityMatcher(request -> !request.getRequestURI().startsWith("/api/"))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(AbstractHttpConfigurer::disable)
                .build();
    }

    /**
     * Fallback da SPA: rotas do React Router (/products, /budgets/12...) devolvem o index.html,
     * senão o F5 dá 404. Caminhos com ponto são arquivos; /api fica com os controllers.
     */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/{rota:(?!api$)[^.]+}").setViewName("forward:/index.html");
        registry.addViewController("/{rota:(?!api$)[^.]+}/{sub:[^.]+}").setViewName("forward:/index.html");
    }

    /** Banco limpo: permissões, unidades, categorias, o cargo Administrador e um admin para o primeiro acesso. */
    @Bean
    ApplicationRunner dadosIniciais(UsuarioRepository usuarios, CargoRepository cargos, PermissaoRepository permissoes,
                                    UnidadeRepository unidades, CategoriaRepository categorias,
                                    PasswordEncoder encoder, TransactionTemplate transacao,
                                    @Value("${app.desktop.admin.email}") String email,
                                    @Value("${app.desktop.admin.senha}") String senha) {
        return args -> transacao.executeWithoutResult(status -> {
            PERMISSOES.forEach((nome, descricao) -> {
                if (permissoes.findByNome(nome).isEmpty()) {
                    permissoes.save(new Permissao(null, nome, descricao));
                }
            });

            // Só com a tabela vazia: o que o cliente apagar não volta a cada início.
            if (unidades.count() == 0) {
                UNIDADES.forEach((nome, abreviacao) -> unidades.save(new Unidade(null, nome, abreviacao)));
            }
            if (categorias.count() == 0) {
                CATEGORIAS.forEach(nome -> categorias.save(new Categoria(null, nome, null)));
            }

            if (usuarios.count() > 0) {
                return;
            }

            Cargo administrador = new Cargo();
            administrador.setNome("Administrador");
            administrador.setDescricao("Cargo com acesso total ao sistema");
            administrador.setPermissoes(new HashSet<>(permissoes.findAll()));
            cargos.save(administrador);

            usuarios.save(Usuario.builder()
                    .nome("Administrador")
                    .email(email)
                    .senhaHash(encoder.encode(senha))
                    .ativo(true)
                    .cargo(administrador)
                    .build());
        });
    }
}
