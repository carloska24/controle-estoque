package br.com.cadservice.estoque.movimentacao;

import br.com.cadservice.estoque.pesquisa.PecaResultado;
import br.com.cadservice.estoque.pesquisa.PesquisaService;
import br.com.cadservice.estoque.posicao.PosicaoRepository;
import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Mesmo fluxo da retirada: le/digita o codigo (GET, o leitor USB envia
 * Enter sozinho), a peca fica escolhida, e so entao preenche os dados
 * da entrada (POST).
 */
@Controller
public class EntradaController {

    private final EntradaService entradaService;
    private final PesquisaService pesquisaService;
    private final PosicaoRepository posicaoRepository;

    public EntradaController(EntradaService entradaService, PesquisaService pesquisaService,
            PosicaoRepository posicaoRepository) {
        this.entradaService = entradaService;
        this.pesquisaService = pesquisaService;
        this.posicaoRepository = posicaoRepository;
    }

    @GetMapping("/entradas")
    public String formulario(@RequestParam(required = false) String codigo,
            @RequestParam(required = false) Long pecaId, Model model) {
        model.addAttribute("codigo", codigo);
        PecaResultado selecionada = null;

        if (pecaId != null) {
            selecionada = pesquisaService.buscarPorId(pecaId).orElse(null);
        } else if (codigo != null && !codigo.isBlank()) {
            List<PecaResultado> encontradas = pesquisaService.localizarParaRetirada(codigo);
            if (encontradas.size() == 1) {
                selecionada = encontradas.get(0);
            } else if (encontradas.isEmpty()) {
                model.addAttribute("erro", "Peça não encontrada para o código \"" + codigo.trim() + "\".");
                if (PesquisaService.pareceCodigoDeBarras(codigo)) {
                    // A tela oferece (so para ADMIN) abrir o cadastro com este codigo ja preenchido.
                    model.addAttribute("codigoNaoEncontrado", codigo.trim());
                }
            } else {
                model.addAttribute("opcoes", encontradas);
            }
        }

        adicionarDados(model, selecionada);
        return "entradas";
    }

    @PostMapping("/entradas")
    public String registrar(@RequestParam Long pecaId,
            @RequestParam Long posicaoId,
            @RequestParam String condicao,
            @RequestParam BigDecimal quantidade,
            @RequestParam(required = false) String numeroLote,
            @RequestParam(required = false) LocalDate validade,
            @RequestParam(required = false) String notaFiscal,
            @AuthenticationPrincipal UsuarioDetails principal,
            Model model) {
        try {
            entradaService.registrar(pecaId, posicaoId, condicao, quantidade, numeroLote, validade, notaFiscal,
                    principal.getUsuario().getId());
            return "redirect:/entradas?registrada";
        } catch (DataAccessException e) {
            model.addAttribute("erro",
                    "Não foi possível registrar a entrada. Confira se a peça exige validade e se a quantidade é maior que zero.");
            adicionarDados(model, pesquisaService.buscarPorId(pecaId).orElse(null));
            return "entradas";
        }
    }

    private void adicionarDados(Model model, PecaResultado selecionada) {
        model.addAttribute("selecionada", selecionada);
        model.addAttribute("posicoes", posicaoRepository.findByAtivoTrueOrderByCodigoAsc());
    }
}
