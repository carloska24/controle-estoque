package br.com.cadservice.estoque.fabricante;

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

/**
 * Cobre as regras da Etapa 1.3 para fabricante: so ADMIN acessa,
 * nome duplicado e rejeitado com mensagem amigavel (nao com erro 500).
 */
@SpringBootTest
@AutoConfigureMockMvc
class FabricanteControllerTest {

    private static final String NOME_TESTE = "Fabricante Teste JUnit";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FabricanteRepository fabricanteRepository;

    @AfterEach
    void limpar() {
        fabricanteRepository.findAll().stream()
                .filter(f -> NOME_TESTE.equals(f.getNome()))
                .forEach(fabricanteRepository::delete);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminConsegueListar() throws Exception {
        mockMvc.perform(get("/fabricantes")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorNaoConsegueListar() throws Exception {
        mockMvc.perform(get("/fabricantes")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminConsegueCriarFabricante() throws Exception {
        mockMvc.perform(post("/fabricantes")
                        .param("nome", NOME_TESTE)
                        .with(SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().is3xxRedirection());

        assertThat(fabricanteRepository.findAll())
                .anyMatch(f -> NOME_TESTE.equals(f.getNome()) && f.isAtivo());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void naoDeixaCriarFabricanteComNomeRepetido() throws Exception {
        fabricanteRepository.save(new Fabricante(NOME_TESTE));

        mockMvc.perform(post("/fabricantes")
                        .param("nome", NOME_TESTE)
                        .with(SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().isOk()); // volta pra tela com a mensagem de erro, nao redireciona

        assertThat(fabricanteRepository.findAll())
                .filteredOn(f -> NOME_TESTE.equals(f.getNome()))
                .hasSize(1);
    }
}
