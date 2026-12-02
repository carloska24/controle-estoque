package br.com.cadservice.estoque.fornecedor;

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
class FornecedorControllerTest {

    private static final String NOME_TESTE = "Fornecedor Teste JUnit";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FornecedorRepository fornecedorRepository;

    @AfterEach
    void limpar() {
        fornecedorRepository.findAll().stream()
                .filter(f -> NOME_TESTE.equals(f.getNome()))
                .forEach(fornecedorRepository::delete);
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorNaoConsegueListar() throws Exception {
        mockMvc.perform(get("/fornecedores")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminConsegueCriarFornecedor() throws Exception {
        mockMvc.perform(post("/fornecedores")
                        .param("nome", NOME_TESTE)
                        .param("contato", "(19) 99999-0000")
                        .with(SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().is3xxRedirection());

        assertThat(fornecedorRepository.findAll())
                .anyMatch(f -> NOME_TESTE.equals(f.getNome()) && f.isAtivo());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void naoDeixaCriarFornecedorComNomeRepetido() throws Exception {
        fornecedorRepository.save(new Fornecedor(NOME_TESTE, null));

        mockMvc.perform(post("/fornecedores")
                        .param("nome", NOME_TESTE)
                        .with(SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().isOk());

        assertThat(fornecedorRepository.findAll())
                .filteredOn(f -> NOME_TESTE.equals(f.getNome()))
                .hasSize(1);
    }
}
