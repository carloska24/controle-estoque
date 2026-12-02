package br.com.cadservice.estoque.seguranca;

import br.com.cadservice.estoque.usuario.UsuarioRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * E aqui que o Spring Security vai buscar o usuario na hora do login:
 * ele chama loadUserByUsername com o que foi digitado no campo "login"
 * e compara a senha (com BCrypt) com o que vier em getPassword().
 */
@Service
public class UsuarioDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    public UsuarioDetailsService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String login) {
        return usuarioRepository.findByLogin(login)
                .map(UsuarioDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("Login ou senha invalidos"));
    }
}
