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

    /**
     * "Meu perfil": a propria pessoa altera o nome e o login.
     * Trocar o login e seguro para o historico, que guarda o NUMERO (id) do
     * usuario e nao o login. O perfil (ADMIN/OPERADOR) NAO muda aqui.
     */
    @Transactional
    public Usuario atualizarMeusDados(Long id, String nome, String login) {
        String nomeLimpo = nome == null ? "" : nome.trim();
        String loginLimpo = login == null ? "" : login.trim();
        if (nomeLimpo.isEmpty() || loginLimpo.isEmpty()) {
            throw new IllegalArgumentException("Preencha o nome e o login.");
        }
        if (nomeLimpo.length() > 100) {
            throw new IllegalArgumentException("O nome pode ter no máximo 100 caracteres.");
        }
        if (loginLimpo.length() > 50 || loginLimpo.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("O login não pode ter espaços e pode ter no máximo 50 caracteres.");
        }
        usuarioRepository.findByLogin(loginLimpo)
                .filter(outro -> !outro.getId().equals(id))
                .ifPresent(outro -> {
                    throw new IllegalArgumentException("Já existe outro usuário com esse login.");
                });
        Usuario usuario = buscar(id);
        usuario.setNome(nomeLimpo);
        usuario.setLogin(loginLimpo);
        return usuarioRepository.save(usuario);
    }

    /**
     * "Meu perfil": a propria pessoa troca a senha. Exige a senha ATUAL
     * (se alguem achar o PC logado, nao consegue trocar a senha) e a
     * confirmacao da nova (evita erro de digitacao).
     */
    @Transactional
    public void trocarMinhaSenha(Long id, String senhaAtual, String novaSenha, String confirmacao) {
        Usuario usuario = buscar(id);
        if (senhaAtual == null || !passwordEncoder.matches(senhaAtual, usuario.getSenhaHash())) {
            throw new IllegalArgumentException("A senha atual não confere.");
        }
        validarSenha(novaSenha);
        if (!novaSenha.equals(confirmacao)) {
            throw new IllegalArgumentException("A confirmação é diferente da nova senha.");
        }
        usuario.setSenhaHash(passwordEncoder.encode(novaSenha));
        usuarioRepository.save(usuario);
    }

    public Usuario buscarPorId(Long id) {
        return buscar(id);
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
