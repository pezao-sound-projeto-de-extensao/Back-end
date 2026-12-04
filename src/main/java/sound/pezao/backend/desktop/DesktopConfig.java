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
import sound.pezao.backend.entities.Permissao;
import sound.pezao.backend.entities.Usuario;
import sound.pezao.backend.repository.CargoRepository;
import sound.pezao.backend.repository.PermissaoRepository;
import sound.pezao.backend.repository.UsuarioRepository;

import java.util.HashSet;
import java.util.LinkedHashMap;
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

    /** Banco limpo: só permissões, o cargo Administrador e um admin para o primeiro acesso. */
    @Bean
    ApplicationRunner dadosIniciais(UsuarioRepository usuarios, CargoRepository cargos, PermissaoRepository permissoes,
                                    PasswordEncoder encoder, TransactionTemplate transacao,
                                    @Value("${app.desktop.admin.email}") String email,
                                    @Value("${app.desktop.admin.senha}") String senha) {
        return args -> transacao.executeWithoutResult(status -> {
            PERMISSOES.forEach((nome, descricao) -> {
                if (permissoes.findByNome(nome).isEmpty()) {
                    permissoes.save(new Permissao(null, nome, descricao));
                }
            });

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
