package br.com.cadservice.estoque.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import br.com.cadservice.estoque.usuario.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * "Meu perfil": cada pessoa ve e altera o proprio nome, login e senha.
 * Cada teste cria um usuario com login unico para nao interferir nos outros.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PerfilControllerTest {

    private static final String SENHA = "SenhaTeste@1";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UsuarioService usuarioService;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private Usuario novoUsuario(Perfil perfil) {
        return usuarioService.criar("Pessoa Teste", "perfil_" + System.nanoTime(), perfil, SENHA);
    }

    @Test
    void sem_login_vai_para_a_tela_de_entrar() throws Exception {
        mockMvc.perform(get("/perfil"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void operador_ve_os_proprios_dados() throws Exception {
        Usuario u = novoUsuario(Perfil.OPERADOR);

        mockMvc.perform(get("/perfil").with(user(new UsuarioDetails(u))))
                .andExpect(status().isOk())
                .andExpect(view().name("perfil"))
                .andExpect(model().attribute("iniciaisUsuario", "PT"))
                .andExpect(model().attribute("perfilUsuario", "OPERADOR"));
    }

    @Test
    void altera_nome_e_login_e_mantem_o_perfil() throws Exception {
        Usuario u = novoUsuario(Perfil.OPERADOR);
        String loginNovo = "novo_" + System.nanoTime();

        mockMvc.perform(post("/perfil").with(user(new UsuarioDetails(u))).with(csrf())
                        .param("nome", "  Nome Novo  ").param("login", loginNovo)
                        .param("perfil", "ADMIN")) // tentativa de virar ADMIN: deve ser ignorada
                .andExpect(redirectedUrl("/perfil?dadosSalvos"));

        Usuario salvo = usuarioRepository.findById(u.getId()).orElseThrow();
        assertThat(salvo.getNome()).isEqualTo("Nome Novo");
        assertThat(salvo.getLogin()).isEqualTo(loginNovo);
        assertThat(salvo.getPerfil()).isEqualTo(Perfil.OPERADOR);
    }

    @Test
    void nao_aceita_login_de_outra_pessoa_nem_com_espaco() throws Exception {
        Usuario u = novoUsuario(Perfil.OPERADOR);
        Usuario outro = novoUsuario(Perfil.OPERADOR);

        mockMvc.perform(post("/perfil").with(user(new UsuarioDetails(u))).with(csrf())
                        .param("nome", "X").param("login", outro.getLogin()))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("erroDados"));

        mockMvc.perform(post("/perfil").with(user(new UsuarioDetails(u))).with(csrf())
                        .param("nome", "X").param("login", "com espaco"))
                .andExpect(model().attributeExists("erroDados"));

        assertThat(usuarioRepository.findById(u.getId()).orElseThrow().getLogin()).isEqualTo(u.getLogin());
    }

    @Test
    void manter_o_proprio_login_e_permitido() throws Exception {
        Usuario u = novoUsuario(Perfil.ADMIN);

        mockMvc.perform(post("/perfil").with(user(new UsuarioDetails(u))).with(csrf())
                        .param("nome", "So Mudei O Nome").param("login", u.getLogin()))
                .andExpect(redirectedUrl("/perfil?dadosSalvos"));
    }

    @Test
    void troca_de_senha_exige_a_senha_atual_e_a_confirmacao() throws Exception {
        Usuario u = novoUsuario(Perfil.OPERADOR);

        // senha atual errada
        mockMvc.perform(post("/perfil/senha").with(user(new UsuarioDetails(u))).with(csrf())
                        .param("senhaAtual", "errada123").param("novaSenha", "NovaSenha@2")
                        .param("confirmacao", "NovaSenha@2"))
                .andExpect(model().attribute("erroSenha", "A senha atual não confere."));

        // confirmacao diferente
        mockMvc.perform(post("/perfil/senha").with(user(new UsuarioDetails(u))).with(csrf())
                        .param("senhaAtual", SENHA).param("novaSenha", "NovaSenha@2")
                        .param("confirmacao", "OutraCoisa@3"))
                .andExpect(model().attributeExists("erroSenha"));

        // nova senha curta
        mockMvc.perform(post("/perfil/senha").with(user(new UsuarioDetails(u))).with(csrf())
                        .param("senhaAtual", SENHA).param("novaSenha", "123")
                        .param("confirmacao", "123"))
                .andExpect(model().attributeExists("erroSenha"));

        assertThat(passwordEncoder.matches(SENHA,
                usuarioRepository.findById(u.getId()).orElseThrow().getSenhaHash())).isTrue();

        // tudo certo
        mockMvc.perform(post("/perfil/senha").with(user(new UsuarioDetails(u))).with(csrf())
                        .param("senhaAtual", SENHA).param("novaSenha", "NovaSenha@2")
                        .param("confirmacao", "NovaSenha@2"))
                .andExpect(redirectedUrl("/perfil?senhaAlterada"));

        assertThat(passwordEncoder.matches("NovaSenha@2",
                usuarioRepository.findById(u.getId()).orElseThrow().getSenhaHash())).isTrue();
    }

    @Test
    void iniciais_usam_primeiro_e_ultimo_nome() {
        assertThat(UsuarioLogadoAdvice.iniciais("joao carlos silva")).isEqualTo("JS");
        assertThat(UsuarioLogadoAdvice.iniciais("Wesley")).isEqualTo("W");
        assertThat(UsuarioLogadoAdvice.iniciais("  ")).isEqualTo("?");
    }
}
