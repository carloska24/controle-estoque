package br.com.cadservice.estoque.web;

import br.com.cadservice.estoque.alerta.AlertaService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Painel inicial: acoes principais (no PC) + alertas de reposicao e validade + ultimas movimentacoes. */
@Controller
public class HomeController {

    private static final int QTD_ULTIMAS_MOVIMENTACOES = 10;

    private final AlertaService alertaService;

    public HomeController(AlertaService alertaService) {
        this.alertaService = alertaService;
    }

    @GetMapping("/")
    public String home(Model model) {
        // Nome e perfil de quem esta logado vem do UsuarioLogadoAdvice (aparecem no avatar).
        model.addAttribute("reposicao", alertaService.reposicao());
        model.addAttribute("vencimentos", alertaService.vencimentos());
        model.addAttribute("ultimasMovimentacoes", alertaService.ultimasMovimentacoes(QTD_ULTIMAS_MOVIMENTACOES));
        return "home";
    }
}
