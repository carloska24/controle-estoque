package br.com.cadservice.estoque.peca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.cadservice.estoque.pesquisa.PesquisaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Ler um codigo de barras NUNCA cadastra peca sozinho: so consulta. Quando o codigo nao existe, o ADMIN
 * pode abrir o cadastro com o codigo ja preenchido, e o Enter do leitor USB nao envia o formulario.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PecaCodigoLidoTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PecaRepository pecaRepository;

    private String html(String url) throws Exception {
        return mockMvc.perform(get(url)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void reconheceTextoComCaraDeCodigoDeBarras() {
        assertThat(PesquisaService.pareceCodigoDeBarras("7891234567895")).isTrue();
        assertThat(PesquisaService.pareceCodigoDeBarras("  ABC-123  ")).isTrue();
        assertThat(PesquisaService.pareceCodigoDeBarras("resistor")).isFalse();        // sem numero
        assertThat(PesquisaService.pareceCodigoDeBarras("bico 1.0mm")).isFalse();      // tem espaco
        assertThat(PesquisaService.pareceCodigoDeBarras("A1")).isFalse();              // curto demais
        assertThat(PesquisaService.pareceCodigoDeBarras("1".repeat(61))).isFalse();    // maior que a coluna
        assertThat(PesquisaService.pareceCodigoDeBarras(null)).isFalse();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void lerCodigoQueNaoExisteNaoCriaPecaEOferecePreencherOCadastro() throws Exception {
        String codigo = "NAOEXISTE" + System.nanoTime();
        long antes = pecaRepository.count();

        for (String tela : new String[] { "/entradas", "/retiradas" }) {
            mockMvc.perform(get(tela).param("codigo", codigo))
                    .andExpect(status().isOk())
                    .andExpect(model().attribute("codigoNaoEncontrado", codigo));
            String pagina = html(tela + "?codigo=" + codigo);
            assertThat(pagina).contains("Cadastrar peça com este código").contains("/pecas?codigoBarras=" + codigo);
        }

        assertThat(pecaRepository.count()).isEqualTo(antes);
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorNaoVeOBotaoDeCadastrar() throws Exception {
        String pagina = html("/entradas?codigo=NAOEXISTE" + System.nanoTime());

        assertThat(pagina).contains("Peça não encontrada").doesNotContain("Cadastrar peça com este código");
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void buscaPorNomeSemResultadoNaoOfereceCadastroComCodigo() throws Exception {
        String pagina = html("/retiradas?codigo=resistorinexistente");

        assertThat(pagina).contains("Peça não encontrada").doesNotContain("Cadastrar peça com este código");
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void cadastroAbreComOCodigoPreenchidoENaoGravaNada() throws Exception {
        long antes = pecaRepository.count();

        String pagina = html("/pecas?codigoBarras=ABC1234567");

        assertThat(pagina).contains("value=\"ABC1234567\"").contains("já está preenchido");
        assertThat(pecaRepository.count()).isEqualTo(antes);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void cadastroSemCodigoVindoDaLeituraNaoMostraOAviso() throws Exception {
        assertThat(html("/pecas")).doesNotContain("já está preenchido");
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void formulariosDePecaTravamOEnterDoLeitor() throws Exception {
        long id = pecaRepository.findAll().stream().findFirst().orElseThrow().getId();

        assertThat(html("/pecas")).contains("data-sem-enter");
        assertThat(html("/pecas/" + id + "/editar")).contains("data-sem-enter");
    }
}
