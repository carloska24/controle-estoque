package br.com.cadservice.estoque.seguranca;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Testa duas coisas pedidas na Etapa 1.2:
 * 1) o login por usuario/senha (com BCrypt) realmente funciona;
 * 2) as regras de acesso por perfil (ADMIN/OPERADOR) sao aplicadas.
 *
 * Cria e remove usuarios de teste proprios a cada teste, para nao
 * depender (nem atrapalhar) os dados que ja existem no banco de teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityConfigTest {

    private static final String SENHA_TESTE = "SenhaForte@123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void criarUsuariosDeTeste() {
        usuarioRepository.save(new Usuario("Admin Teste JUnit", "admin_junit",
                passwordEncoder.encode(SENHA_TESTE), Perfil.ADMIN));
        usuarioRepository.save(new Usuario("Operador Teste JUnit", "operador_junit",
                passwordEncoder.encode(SENHA_TESTE), Perfil.OPERADOR));
    }

    @AfterEach
    void removerUsuariosDeTeste() {
        usuarioRepository.findByLogin("admin_junit").ifPresent(usuarioRepository::delete);
        usuarioRepository.findByLogin("operador_junit").ifPresent(usuarioRepository::delete);
    }

    @Test
    void paginaDeLoginEhPublica() throws Exception {
        mockMvc.perform(get("/login")).andExpect(status().isOk());
    }

    @Test
    void acessarPaginaInicialSemLoginRedirecionaParaLogin() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().is3xxRedirection());
    }

    @Test
    void loginComSenhaCorretaFunciona() throws Exception {
        mockMvc.perform(formLogin().user("admin_junit").password(SENHA_TESTE))
                .andExpect(authenticated())
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void loginComSenhaErradaNaoFunciona() throws Exception {
        mockMvc.perform(formLogin().user("admin_junit").password("senha-errada"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrlPattern("/login?*"));
    }

    @Test
    @WithMockUser(username = "qualquer", roles = "ADMIN")
    void adminConsegueAcessarRotaDeUsuarios() throws Exception {
        mockMvc.perform(get("/usuarios")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "qualquer", roles = "OPERADOR")
    void operadorNaoConsegueAcessarRotaDeUsuarios() throws Exception {
        mockMvc.perform(get("/usuarios")).andExpect(status().isForbidden());
    }
}
