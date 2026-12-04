package br.com.cadservice.estoque.alerta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.cadservice.estoque.peca.PecaService;
import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/** Painel, selo de alertas na navbar e exportacao CSV da reposicao. */
@SpringBootTest
@AutoConfigureMockMvc
class AlertaControllerTest {

    private static final String LOGIN = "painel_junit";
    private static final String SENHA = "SenhaForte@123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PecaService pecaService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Usuario usuario() {
        return usuarioRepository.findByLogin(LOGIN)
                .orElseGet(() -> usuarioRepository.save(new Usuario("Painel JUnit", LOGIN,
                        passwordEncoder.encode(SENHA), Perfil.OPERADOR)));
    }

    @Test
    void painelMostraAlertasEUltimasMovimentacoes() throws Exception {
        usuario();
        MockHttpSession sessao = (MockHttpSession) mockMvc.perform(formLogin().user(LOGIN).password(SENHA))
                .andReturn().getRequest().getSession();

        mockMvc.perform(get("/").session(sessao))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("reposicao", "vencimentos", "ultimasMovimentacoes",
                        "totalAlertas"));
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void seloDeAlertasApareceTambemEmOutrasTelas() throws Exception {
        mockMvc.perform(get("/buscar"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("totalAlertas"));
    }

    @Test
    void telaDeLoginNaoCalculaAlertas() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalAlertas", nullValue()));
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void exportaReposicaoEmCsvParaOExcel() throws Exception {
        // Nome com ";" de proposito: precisa vir entre aspas, senao quebraria a coluna.
        String nome = "Peca CSV; JUnit " + System.nanoTime();
        pecaService.cadastrar(nome, null, "PN-CSV-1", null, null, null, false, new BigDecimal("2.5"),
                new BigDecimal("10"), null, null, usuario().getId());

        var resposta = mockMvc.perform(get("/reposicao.csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.startsWith("attachment; filename=\"reposicao-")))
                .andReturn().getResponse();

        assertThat(resposta.getContentType()).startsWith("text/csv");
        String csv = resposta.getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿Código interno;Part number;Peça;Unidade;Saldo disponível;Ponto de pedido;");
        assertThat(csv).contains(";PN-CSV-1;\"" + nome + "\";UN;0;2,5;10\r\n");
    }

    @Test
    void csvSemLoginRedirecionaParaLogin() throws Exception {
        mockMvc.perform(get("/reposicao.csv")).andExpect(redirectedUrl("/login"));
    }
}
