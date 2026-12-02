package br.com.cadservice.estoque.posicao;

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
class PosicaoControllerTest {

    private static final String ARMARIO_TESTE = "ZZ";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PosicaoRepository posicaoRepository;

    @AfterEach
    void limpar() {
        posicaoRepository.findAll().stream()
                .filter(p -> ARMARIO_TESTE.equals(p.getArmario()))
                .forEach(posicaoRepository::delete);
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorNaoConsegueListar() throws Exception {
        mockMvc.perform(get("/posicoes")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminConsegueCriarPosicaoEoCodigoEhGeradoPeloBanco() throws Exception {
        mockMvc.perform(post("/posicoes")
                        .param("armario", ARMARIO_TESTE)
                        .param("prateleira", "09")
                        .param("gaveta", "X")
                        .with(SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().is3xxRedirection());

        Posicao criada = posicaoRepository.findAll().stream()
                .filter(p -> ARMARIO_TESTE.equals(p.getArmario()))
                .findFirst()
                .orElseThrow();
        assertThat(criada.getCodigo()).isEqualTo("ZZ-09-X");
    }
}
