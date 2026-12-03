package br.com.cadservice.estoque.historico;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class HistoricoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorConsegueVerOHistorico() throws Exception {
        mockMvc.perform(get("/historico"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("pagina", "usuarios", "maquinas"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void filtrosVaziosVindosDoFormularioSaoAceitos() throws Exception {
        // O formulario envia campos em branco (de=&ate=&usuarioId=...): nao pode dar erro.
        mockMvc.perform(get("/historico").param("de", "").param("ate", "").param("peca", "")
                        .param("tipo", "").param("condicao", "").param("usuarioId", "").param("maquinaId", ""))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void filtroDePeriodoFuncionaPeloFormulario() throws Exception {
        mockMvc.perform(get("/historico").param("de", "2026-01-01").param("ate", "2026-12-31"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void historicoNaoTemRotaParaAlterarNada() throws Exception {
        // Imutavel: POST no historico nao existe (405 = metodo nao permitido).
        mockMvc.perform(post("/historico").with(SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void semLoginRedirecionaParaLogin() throws Exception {
        mockMvc.perform(get("/historico")).andExpect(redirectedUrl("/login"));
    }
}
