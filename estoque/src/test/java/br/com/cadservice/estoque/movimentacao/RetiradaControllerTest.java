package br.com.cadservice.estoque.movimentacao;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.cadservice.estoque.maquina.Maquina;
import br.com.cadservice.estoque.maquina.MaquinaRepository;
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

    private static final String NOME_MAQUINA_INATIVA = "Maquina Inativa Teste JUnit";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MaquinaRepository maquinaRepository;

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

    @Test
    @WithMockUser(roles = "OPERADOR")
    void maquinaInativaNaoApareceComoDestino() throws Exception {
        Maquina inativa = maquinaRepository.findAll().stream()
                .filter(m -> NOME_MAQUINA_INATIVA.equals(m.getNome()))
                .findFirst()
                .orElseGet(() -> maquinaRepository.save(new Maquina(NOME_MAQUINA_INATIVA, null, null)));
        inativa.setAtivo(false);
        maquinaRepository.save(inativa);

        mockMvc.perform(get("/retiradas"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("maquinas",
                        not(hasItem(hasProperty("nome", is(NOME_MAQUINA_INATIVA))))));
    }
}
