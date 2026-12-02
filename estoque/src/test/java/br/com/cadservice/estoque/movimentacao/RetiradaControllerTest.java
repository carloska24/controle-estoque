package br.com.cadservice.estoque.movimentacao;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * "Retirar" e usado por ADMIN e OPERADOR no dia a dia -- a
 * autorizacao extra de peca USADA e tratada dentro da tela, nao por
 * restricao de rota.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RetiradaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorConsegueAcessarFormularioDeRetirada() throws Exception {
        mockMvc.perform(get("/retiradas")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminConsegueAcessarFormularioDeRetirada() throws Exception {
        mockMvc.perform(get("/retiradas")).andExpect(status().isOk());
    }
}
