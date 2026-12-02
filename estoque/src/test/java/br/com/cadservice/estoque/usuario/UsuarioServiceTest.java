package br.com.cadservice.estoque.usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Parte com banco de verdade (criar, login repetido, hash, senha curta)
 * e parte com repositorio "de mentira" (Mockito) para as travas de
 * inativacao -- no banco compartilhado ja existem varios ADMINs, entao
 * nao da para montar o cenario "ultimo admin ativo" de verdade.
 * Usuarios criados aqui nao tem movimentacao, entao podem ser apagados.
 */
@SpringBootTest
class UsuarioServiceTest {

    private static final String PREFIXO_LOGIN = "usr_svc_junit_";

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @AfterEach
    void limpar() {
        usuarioRepository.findAll().forEach(u -> {
            if (u.getLogin().startsWith(PREFIXO_LOGIN)) {
                usuarioRepository.delete(u);
            }
        });
    }

    private String loginUnico() {
        return PREFIXO_LOGIN + System.nanoTime();
    }

    @Test
    void criaUsuarioGravandoSenhaComoHashBCrypt() {
        String login = loginUnico();

        Usuario criado = usuarioService.criar("Teste Servico", login, Perfil.OPERADOR, "senha-segura-1");

        Usuario salvo = usuarioRepository.findById(criado.getId()).orElseThrow();
        assertThat(salvo.getSenhaHash()).isNotEqualTo("senha-segura-1").startsWith("$2");
        assertThat(passwordEncoder.matches("senha-segura-1", salvo.getSenhaHash())).isTrue();
        assertThat(salvo.getPerfil()).isEqualTo(Perfil.OPERADOR);
        assertThat(salvo.isAtivo()).isTrue();
    }

    @Test
    void recusaLoginRepetido() {
        String login = loginUnico();
        usuarioService.criar("Primeiro", login, Perfil.OPERADOR, "senha-segura-1");

        assertThatThrownBy(() -> usuarioService.criar("Segundo", login, Perfil.OPERADOR, "senha-segura-2"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("login");
    }

    @Test
    void recusaSenhaCurta() {
        assertThatThrownBy(() -> usuarioService.criar("Teste", loginUnico(), Perfil.OPERADOR, "curta"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("8 caracteres");
    }

    @Test
    void trocaDeSenhaGravaNovoHash() {
        Usuario criado = usuarioService.criar("Teste", loginUnico(), Perfil.OPERADOR, "senha-antiga-1");

        usuarioService.trocarSenha(criado.getId(), "senha-nova-123");

        Usuario salvo = usuarioRepository.findById(criado.getId()).orElseThrow();
        assertThat(passwordEncoder.matches("senha-nova-123", salvo.getSenhaHash())).isTrue();
        assertThat(passwordEncoder.matches("senha-antiga-1", salvo.getSenhaHash())).isFalse();
    }

    @Test
    void inativaEReativaOutroUsuario() {
        Usuario criado = usuarioService.criar("Teste", loginUnico(), Perfil.OPERADOR, "senha-segura-1");
        Long outroId = -1L;

        usuarioService.alternarStatus(criado.getId(), outroId);
        assertThat(usuarioRepository.findById(criado.getId()).orElseThrow().isAtivo()).isFalse();

        usuarioService.alternarStatus(criado.getId(), outroId);
        assertThat(usuarioRepository.findById(criado.getId()).orElseThrow().isAtivo()).isTrue();
    }

    @Test
    void naoPermiteInativarOProprioUsuario() {
        Usuario criado = usuarioService.criar("Teste", loginUnico(), Perfil.OPERADOR, "senha-segura-1");

        assertThatThrownBy(() -> usuarioService.alternarStatus(criado.getId(), criado.getId()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("próprio");
        assertThat(usuarioRepository.findById(criado.getId()).orElseThrow().isAtivo()).isTrue();
    }

    @Test
    void naoPermiteInativarOUltimoAdminAtivo() {
        UsuarioRepository repoFalso = mock(UsuarioRepository.class);
        Usuario unicoAdmin = new Usuario("Unico", "unico", "hash", Perfil.ADMIN);
        when(repoFalso.findById(7L)).thenReturn(Optional.of(unicoAdmin));
        when(repoFalso.countByPerfilAndAtivoTrue(Perfil.ADMIN)).thenReturn(1L);
        UsuarioService service = new UsuarioService(repoFalso, passwordEncoder);

        assertThatThrownBy(() -> service.alternarStatus(7L, 99L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("administrador ativo");
        verify(repoFalso, never()).save(any());
    }

    @Test
    void permiteInativarAdminQuandoHaOutroAtivo() {
        UsuarioRepository repoFalso = mock(UsuarioRepository.class);
        Usuario admin = new Usuario("Admin", "admin", "hash", Perfil.ADMIN);
        when(repoFalso.findById(7L)).thenReturn(Optional.of(admin));
        when(repoFalso.countByPerfilAndAtivoTrue(Perfil.ADMIN)).thenReturn(2L);
        UsuarioService service = new UsuarioService(repoFalso, passwordEncoder);

        service.alternarStatus(7L, 99L);

        assertThat(admin.isAtivo()).isFalse();
        verify(repoFalso).save(admin);
    }
}
