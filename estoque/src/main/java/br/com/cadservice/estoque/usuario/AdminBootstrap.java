package br.com.cadservice.estoque.usuario;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Cria o primeiro usuario ADMIN quando o banco ainda nao tem nenhum
 * usuario cadastrado. Roda uma vez, sozinho, ao iniciar a aplicacao.
 *
 * A senha NUNCA fica fixa no codigo: ela vem das variaveis de ambiente
 * ADMIN_LOGIN e ADMIN_SENHA, que voce define no Windows antes de rodar
 * a aplicacao pela primeira vez. Depois que o admin existe, essas
 * variaveis nao sao mais usadas (pode ate remove-las).
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    public AdminBootstrap(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
            Environment environment) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (usuarioRepository.count() > 0) {
            return;
        }

        String login = environment.getProperty("ADMIN_LOGIN");
        String senha = environment.getProperty("ADMIN_SENHA");
        String nome = environment.getProperty("ADMIN_NOME", "Administrador");

        if (login == null || login.isBlank() || senha == null || senha.isBlank()) {
            log.warn("Nenhum usuario cadastrado e as variaveis de ambiente ADMIN_LOGIN / "
                    + "ADMIN_SENHA nao foram definidas. Ninguem vai conseguir logar ate voce "
                    + "defini-las e reiniciar a aplicacao.");
            return;
        }

        Usuario admin = new Usuario(nome, login, passwordEncoder.encode(senha), Perfil.ADMIN);
        usuarioRepository.save(admin);
        log.info("Usuario ADMIN inicial '{}' criado com sucesso.", login);
    }
}
