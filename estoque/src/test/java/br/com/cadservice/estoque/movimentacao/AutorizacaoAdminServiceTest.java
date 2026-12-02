package br.com.cadservice.estoque.movimentacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * A autorizacao da retirada de peca USADA acontece na hora, sem
 * tabela de "pedido pendente": se quem esta logado ja e ADMIN, a
 * autorizacao e automatica; se e OPERADOR, precisa de login+senha
 * validos de um ADMIN.
 */
@SpringBootTest
class AutorizacaoAdminServiceTest {

    private static final String SENHA_TESTE = "SenhaForte@123";

    @Autowired
    private AutorizacaoAdminService autorizacaoAdminService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Usuario adminDeTeste() {
        return usuarioRepository.findByLogin("autorizacao_admin_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Admin Autorizacao JUnit",
                        "autorizacao_admin_junit", passwordEncoder.encode(SENHA_TESTE), Perfil.ADMIN)));
    }

    private Usuario operadorDeTeste() {
        return usuarioRepository.findByLogin("autorizacao_operador_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Operador Autorizacao JUnit",
                        "autorizacao_operador_junit", passwordEncoder.encode(SENHA_TESTE), Perfil.OPERADOR)));
    }

    @Test
    void adminLogadoEhAutorizadoAutomaticamente() {
        Usuario admin = adminDeTeste();
        Long autorizadoPor = autorizacaoAdminService.autorizar(new UsuarioDetails(admin), null, null);
        assertThat(autorizadoPor).isEqualTo(admin.getId());
    }

    @Test
    void operadorSemCredencialDeAdminEhRecusado() {
        Usuario operador = operadorDeTeste();
        assertThatThrownBy(() -> autorizacaoAdminService.autorizar(new UsuarioDetails(operador), null, null))
                .isInstanceOf(AutorizacaoNecessariaException.class);
    }

    @Test
    void operadorComSenhaErradaDeAdminEhRecusado() {
        Usuario operador = operadorDeTeste();
        Usuario admin = adminDeTeste();
        assertThatThrownBy(() -> autorizacaoAdminService.autorizar(new UsuarioDetails(operador),
                admin.getLogin(), "senha-errada"))
                .isInstanceOf(AutorizacaoNecessariaException.class);
    }

    @Test
    void operadorComCredencialCorretaDeAdminEhAutorizado() {
        Usuario operador = operadorDeTeste();
        Usuario admin = adminDeTeste();
        Long autorizadoPor = autorizacaoAdminService.autorizar(new UsuarioDetails(operador), admin.getLogin(),
                SENHA_TESTE);
        assertThat(autorizadoPor).isEqualTo(admin.getId());
    }
}
