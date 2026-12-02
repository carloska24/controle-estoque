package br.com.cadservice.estoque.peca;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Cadastro de peca e um "cadastro de apoio" mais sensivel (afeta todo o
 * estoque), por isso so ADMIN pode acessar -- igual fabricantes,
 * fornecedores, maquinas e posicoes.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PecaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorNaoConsegueAcessarCadastroDePecas() throws Exception {
        mockMvc.perform(get("/pecas")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminConsegueAcessarCadastroDePecas() throws Exception {
        mockMvc.perform(get("/pecas")).andExpect(status().isOk());
    }
}
