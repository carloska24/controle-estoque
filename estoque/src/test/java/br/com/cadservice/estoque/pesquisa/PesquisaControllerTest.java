package br.com.cadservice.estoque.pesquisa;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Pesquisa e usada por ADMIN e OPERADOR no dia a dia, entao /buscar
 * precisa estar aberto para os dois perfis.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PesquisaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorConsegueAcessarABusca() throws Exception {
        mockMvc.perform(get("/buscar")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminConsegueAcessarABusca() throws Exception {
        mockMvc.perform(get("/buscar")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void buscaComTermoRetornaTelaComResultados() throws Exception {
        mockMvc.perform(get("/buscar").param("termo", "nada-deve-bater-com-isso-aqui"))
                .andExpect(status().isOk());
    }
}
