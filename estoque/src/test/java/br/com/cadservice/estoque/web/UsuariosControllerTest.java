package br.com.cadservice.estoque.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class UsuariosControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminVeAListaDeUsuarios() throws Exception {
        mockMvc.perform(get("/usuarios"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("usuarios", "perfis"));
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorNaoVeNemGravaUsuarios() throws Exception {
        mockMvc.perform(get("/usuarios")).andExpect(status().isForbidden());
        mockMvc.perform(post("/usuarios").with(csrf())
                .param("nome", "X").param("login", "x").param("perfil", "ADMIN").param("senha", "12345678"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/usuarios/1/senha").with(csrf()).param("novaSenha", "12345678"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void senhaCurtaVoltaParaATelaComErro() throws Exception {
        mockMvc.perform(post("/usuarios").with(csrf())
                .param("nome", "Teste").param("login", "usr_ctrl_junit_curta")
                .param("perfil", "OPERADOR").param("senha", "123"))
                .andExpect(status().isOk())
                .andExpect(view().name("usuarios"))
                .andExpect(model().attributeExists("erro"));
    }
}
