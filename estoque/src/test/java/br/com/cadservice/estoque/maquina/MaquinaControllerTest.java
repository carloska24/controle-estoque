package br.com.cadservice.estoque.maquina;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class MaquinaControllerTest {

    private static final String NOME_TESTE = "Maquina Teste JUnit";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MaquinaRepository maquinaRepository;

    @AfterEach
    void limpar() {
        maquinaRepository.findAll().stream()
                .filter(m -> NOME_TESTE.equals(m.getNome()))
                .forEach(maquinaRepository::delete);
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorNaoConsegueListar() throws Exception {
        mockMvc.perform(get("/maquinas")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminConsegueCriarEInativarMaquina() throws Exception {
        mockMvc.perform(post("/maquinas")
                        .param("nome", NOME_TESTE)
                        .param("modelo", "NXT")
                        .with(SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().is3xxRedirection());

        Maquina criada = maquinaRepository.findAll().stream()
                .filter(m -> NOME_TESTE.equals(m.getNome()))
                .findFirst()
                .orElseThrow();
        assertThat(criada.isAtivo()).isTrue();

        mockMvc.perform(post("/maquinas/{id}/alternar-status", criada.getId())
                        .with(SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().is3xxRedirection());

        assertThat(maquinaRepository.findById(criada.getId()).orElseThrow().isAtivo()).isFalse();
    }
}
