package br.com.cadservice.estoque.movimentacao;

import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Peca USADA so pode ser retirada com autorizacao de um ADMIN (regra
 * do proprio banco). Como "movimentacao" so recebe INSERT -- nao da
 * para gravar um "pedido pendente" esperando aprovacao depois -- a
 * autorizacao tem que acontecer na hora, na mesma tela da retirada:
 * se quem esta retirando ja e ADMIN, a autorizacao e automatica (mas
 * fica registrada); se e OPERADOR, precisa digitar login e senha de
 * um ADMIN ali mesmo.
 */
@Service
public class AutorizacaoAdminService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public AutorizacaoAdminService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public Long autorizar(UsuarioDetails principal, String adminLogin, String adminSenha) {
        Usuario usuarioLogado = principal.getUsuario();
        if (usuarioLogado.getPerfil() == Perfil.ADMIN) {
            return usuarioLogado.getId();
        }

        if (adminLogin == null || adminLogin.isBlank() || adminSenha == null || adminSenha.isBlank()) {
            throw new AutorizacaoNecessariaException(
                    "Retirada de peça usada exige a autorização de um administrador.");
        }

        Usuario admin = usuarioRepository.findByLogin(adminLogin)
                .filter(u -> u.isAtivo() && u.getPerfil() == Perfil.ADMIN)
                .orElseThrow(() -> new AutorizacaoNecessariaException("Login de administrador inválido."));

        if (!passwordEncoder.matches(adminSenha, admin.getSenhaHash())) {
            throw new AutorizacaoNecessariaException("Senha de administrador incorreta.");
        }

        return admin.getId();
    }
}
