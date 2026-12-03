package br.com.cadservice.estoque.peca;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * A lista de pecas e paginada (25 por vez) e tem busca: com milhares de pecas,
 * carregar tudo de uma vez deixava a tela impraticavel no celular.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PecaPaginacaoTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PecaService pecaService;
    @Autowired
    private UsuarioRepository usuarioRepository;

    /** Cria 27 pecas com um prefixo unico e devolve o prefixo (nao interfere em outros testes). */
    private String criarPecasComPrefixoUnico() {
        Long usuarioId = usuarioRepository.findByLogin("peca_pag_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Peca Pag JUnit", "peca_pag_junit", "x",
                        Perfil.ADMIN)))
                .getId();
        String prefixo = "ZPag" + System.nanoTime();
        for (int i = 1; i <= 27; i++) {
            pecaService.cadastrar(prefixo + "-" + String.format("%02d", i), null, null, null, null, null, false,
                    null, null, null, null, usuarioId);
        }
        return prefixo;
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void primeira_pagina_mostra_25_pecas_e_indica_que_ha_proxima() throws Exception {
        String prefixo = criarPecasComPrefixoUnico();

        mockMvc.perform(get("/pecas").param("q", prefixo))
                .andExpect(status().isOk())
                .andExpect(model().attribute("pecas", hasSize(25)))
                .andExpect(model().attribute("temProxima", true))
                .andExpect(model().attribute("pagina", 1));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void segunda_pagina_mostra_o_restante_e_nao_tem_proxima() throws Exception {
        String prefixo = criarPecasComPrefixoUnico();

        mockMvc.perform(get("/pecas").param("q", prefixo).param("pagina", "2"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("pecas", hasSize(2)))
                .andExpect(model().attribute("temProxima", false));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void busca_ignora_maiusculas_e_acha_pelo_codigo_interno() throws Exception {
        String prefixo = criarPecasComPrefixoUnico();

        mockMvc.perform(get("/pecas").param("q", prefixo.toLowerCase()).param("pagina", "2"))
                .andExpect(model().attribute("pecas", hasSize(2)));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void caracteres_coringa_do_like_sao_tratados_como_texto_comum() throws Exception {
        String prefixo = criarPecasComPrefixoUnico();

        // "_" no LIKE significa "qualquer letra"; aqui tem que ser so um underscore (que nao existe nos nomes).
        mockMvc.perform(get("/pecas").param("q", prefixo + "_0"))
                .andExpect(model().attribute("pecas", hasSize(0)));
        // "%" sozinho nao pode trazer tudo; nenhum nome do teste tem "%".
        mockMvc.perform(get("/pecas").param("q", prefixo + "%"))
                .andExpect(model().attribute("pecas", hasSize(0)));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void pagina_invalida_vira_primeira_pagina() throws Exception {
        mockMvc.perform(get("/pecas").param("pagina", "-5"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("pagina", 1));
    }
}
