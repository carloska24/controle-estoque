package br.com.cadservice.estoque.pesquisa;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Pesquisa fica aberta para ADMIN e OPERADOR (os dois usam no dia a
 * dia). E GET de proposito -- assim da pra favoritar/compartilhar o
 * link de uma busca e o leitor USB (que so digita e manda Enter)
 * funciona sem precisar de nenhum JavaScript especial.
 */
@Controller
public class PesquisaController {

    private final PesquisaService pesquisaService;

    public PesquisaController(PesquisaService pesquisaService) {
        this.pesquisaService = pesquisaService;
    }

    @GetMapping("/buscar")
    public String buscar(@RequestParam(required = false) String termo,
            @RequestParam(required = false) String condicao,
            @RequestParam(required = false, defaultValue = "false") boolean abaixoPontoPedido,
            @RequestParam(required = false, defaultValue = "false") boolean validadeProxima,
            Model model) {

        model.addAttribute("termo", termo);
        model.addAttribute("condicao", condicao);
        model.addAttribute("abaixoPontoPedido", abaixoPontoPedido);
        model.addAttribute("validadeProxima", validadeProxima);

        boolean pesquisou = (termo != null && !termo.isBlank()) || (condicao != null && !condicao.isBlank())
                || abaixoPontoPedido || validadeProxima;
        model.addAttribute("pesquisou", pesquisou);

        if (pesquisou) {
            model.addAttribute("resultados",
                    pesquisaService.buscar(termo, condicao, abaixoPontoPedido, validadeProxima));
        }

        return "buscar";
    }
}
