package br.com.cadservice.estoque.usuario;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regras do cadastro de usuarios. A senha entra aqui em texto puro so
 * por um instante: vira hash BCrypt antes de qualquer gravacao.
 * Usuario nunca e apagado (o historico de movimentacoes aponta para
 * ele): so inativado.
 */
@Service
public class UsuarioService {

    static final int TAMANHO_MINIMO_SENHA = 8;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Usuario criar(String nome, String login, Perfil perfil, String senha) {
        if (nome == null || nome.isBlank() || login == null || login.isBlank() || perfil == null) {
            throw new IllegalArgumentException("Preencha nome, login e perfil.");
        }
        validarSenha(senha);
        String loginLimpo = login.trim();
        if (usuarioRepository.findByLogin(loginLimpo).isPresent()) {
            throw new IllegalArgumentException("Já existe um usuário com esse login.");
        }
        return usuarioRepository.save(new Usuario(nome.trim(), loginLimpo, passwordEncoder.encode(senha), perfil));
    }

    @Transactional
    public void alternarStatus(Long id, Long idDoUsuarioLogado) {
        Usuario usuario = buscar(id);
        if (usuario.isAtivo()) {
            if (id.equals(idDoUsuarioLogado)) {
                throw new IllegalArgumentException("Você não pode inativar o seu próprio usuário.");
            }
            if (usuario.getPerfil() == Perfil.ADMIN
                    && usuarioRepository.countByPerfilAndAtivoTrue(Perfil.ADMIN) <= 1) {
                throw new IllegalArgumentException("O sistema precisa de pelo menos um administrador ativo.");
            }
        }
        usuario.setAtivo(!usuario.isAtivo());
        usuarioRepository.save(usuario);
    }

    @Transactional
    public void trocarSenha(Long id, String novaSenha) {
        validarSenha(novaSenha);
        Usuario usuario = buscar(id);
        usuario.setSenhaHash(passwordEncoder.encode(novaSenha));
        usuarioRepository.save(usuario);
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado."));
    }

    private void validarSenha(String senha) {
        if (senha == null || senha.length() < TAMANHO_MINIMO_SENHA) {
            throw new IllegalArgumentException(
                    "A senha precisa ter pelo menos " + TAMANHO_MINIMO_SENHA + " caracteres.");
        }
    }
}
